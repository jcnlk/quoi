#!/usr/bin/env bash
# Lint Kotlin with ktlint, but only on lines added since a base revision.
#
# Existing code predates ktlint and is not reformatted.
# Run locally:  scripts/check-kotlin-style.sh [base-revision]
#
# The base revision defaults to the merge base with origin/multiversion.
set -euo pipefail

# shellcheck source=scripts/lint-tools.sh
source "$(dirname "$0")/lint-tools.sh"

base=${1:-$(git merge-base HEAD origin/multiversion)}

ktlint=$(install_ktlint)
reviewdog=$(install_reviewdog)

report_dir=$(mktemp -d)
trap 'rm -rf "$report_dir"' EXIT

# ktlint also fails on unchanged code. reviewdog decides from the added lines.
"$ktlint" --relative --log-level=error --reporter=checkstyle \
    'src/**/*.kt' '*.kts' > "$report_dir/ktlint.xml" || true
grep -q '</checkstyle>' "$report_dir/ktlint.xml" || { echo 'ktlint produced no report' >&2; exit 1; }

"$reviewdog" -f=checkstyle -name=ktlint \
    -diff="git diff --no-ext-diff $base" \
    -filter-mode=added -fail-level=any -reporter=local \
    < "$report_dir/ktlint.xml"
