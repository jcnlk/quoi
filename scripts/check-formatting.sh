#!/usr/bin/env bash
# Check files against .editorconfig with editorconfig-checker.
#
# Arguments are passed to editorconfig-checker.
set -euo pipefail

# shellcheck source=scripts/lint-tools.sh
source "$(dirname "$0")/lint-tools.sh"

checker=$(install_editorconfig_checker)
"$checker" "$@"
