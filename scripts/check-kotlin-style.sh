#!/usr/bin/env bash
# Lint Kotlin with ktlint, but only on lines added since a base revision.
#
# Existing code predates ktlint and is not reformatted.
# Run locally:  scripts/check-kotlin-style.sh [base-revision]
#
# The base revision defaults to the merge base with origin/multiversion.
set -euo pipefail

ktlint_version="1.8.0"
ktlint_sha256="a3fd620207d5c40da6ca789b95e7f823c54e854b7fade7f613e91096a3706d75"
reviewdog_version="0.21.3"
reviewdog_sha256="7029c2faf54e1237454cae8f1adf876c965b3d13d054f1a392206459091af4a1"

base=${1:-$(git merge-base HEAD origin/multiversion)}

tools_dir=$(mktemp -d)
trap 'rm -rf "$tools_dir"' EXIT

download() {
    curl --fail --silent --show-error --location --retry 2 --max-time 60 --output "$1" "$2"
    printf '%s  %s\n' "$3" "$1" | sha256sum --check --quiet
}

download "$tools_dir/ktlint" \
    "https://github.com/ktlint/ktlint/releases/download/$ktlint_version/ktlint" \
    "$ktlint_sha256"
chmod +x "$tools_dir/ktlint"

download "$tools_dir/reviewdog.tar.gz" \
    "https://github.com/reviewdog/reviewdog/releases/download/v$reviewdog_version/reviewdog_${reviewdog_version}_Linux_x86_64.tar.gz" \
    "$reviewdog_sha256"
tar -xzf "$tools_dir/reviewdog.tar.gz" -C "$tools_dir" reviewdog

# ktlint also fails on unchanged code. reviewdog decides from the added lines.
"$tools_dir/ktlint" --relative --log-level=error --reporter=checkstyle \
    'src/**/*.kt' '*.kts' > "$tools_dir/ktlint.xml" || true
grep -q '</checkstyle>' "$tools_dir/ktlint.xml" || { echo 'ktlint produced no report' >&2; exit 1; }

"$tools_dir/reviewdog" -f=checkstyle -name=ktlint \
    -diff="git diff --no-ext-diff $base" \
    -filter-mode=added -fail-level=any -reporter=local \
    < "$tools_dir/ktlint.xml"
