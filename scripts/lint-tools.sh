#!/usr/bin/env bash
# Download pinned lint tools into a local cache and verify them.
#
# Sourced by the check scripts. Each tool is pinned to a release tag and the
# SHA-256 of one release file. Renovate updates both together.
# Archives are checked against the release's checksums.txt, which is pinned.
#
# Cache location: $QUOI_LINT_CACHE, else $XDG_CACHE_HOME/quoi-lint, else ~/.cache/quoi-lint.

# renovate: datasource=github-release-attachments depName=editorconfig-checker/editorconfig-checker
editorconfig_checker_version="v4.0.2"
editorconfig_checker_sha256="0fd3721a746f5bb73851a007c8b1bc8ece1ce15204a56cba27b0d8266eb73599"

# renovate: datasource=github-release-attachments depName=ktlint/ktlint
ktlint_version="1.8.0"
ktlint_sha256="a3fd620207d5c40da6ca789b95e7f823c54e854b7fade7f613e91096a3706d75"

# renovate: datasource=github-release-attachments depName=reviewdog/reviewdog
reviewdog_version="v0.21.3"
reviewdog_sha256="530e85c452d28c3a71227dbed6822a3d2e18d8e279846975fce96b4d0afd4109"

lint_cache_dir=${QUOI_LINT_CACHE:-${XDG_CACHE_HOME:-$HOME/.cache}/quoi-lint}

case $(uname -s) in
    Linux) lint_os=linux ;;
    Darwin) lint_os=darwin ;;
    MINGW* | MSYS* | CYGWIN*) lint_os=windows ;;
    *) echo "lint-tools: unsupported OS $(uname -s)" >&2; exit 1 ;;
esac
case $(uname -m) in
    x86_64 | amd64) lint_arch=amd64 ;;
    arm64 | aarch64) lint_arch=arm64 ;;
    *) echo "lint-tools: unsupported CPU $(uname -m)" >&2; exit 1 ;;
esac
lint_exe=""
[ "$lint_os" = windows ] && lint_exe=".exe"

sha256_of() {
    if command -v sha256sum > /dev/null; then
        sha256sum "$1" | cut -d' ' -f1
    else
        shasum -a 256 "$1" | cut -d' ' -f1
    fi
}

# Download a file unless a verified copy is cached, then verify it.
fetch_verified() {
    local url=$1 dest=$2 expected=$3
    if [ ! -f "$dest" ] || [ "$(sha256_of "$dest")" != "$expected" ]; then
        mkdir -p "$(dirname "$dest")"
        curl --fail --silent --show-error --location --retry 2 --max-time 120 --output "$dest.part" "$url"
        mv "$dest.part" "$dest"
    fi
    if [ "$(sha256_of "$dest")" != "$expected" ]; then
        rm -f "$dest"
        echo "lint-tools: checksum mismatch for $url" >&2
        exit 1
    fi
}

# Print the checksum listed for a file name in a checksums.txt.
listed_sha256() {
    local sum
    sum=$(awk -v name="$2" '$2 == name || $2 == "*" name { print $1 }' "$1")
    [ -n "$sum" ] || { echo "lint-tools: $2 is not listed in $1" >&2; exit 1; }
    echo "$sum"
}

# Fetch a release archive listed in a pinned checksums.txt and extract one binary.
# Prints the binary's path.
install_from_release() {
    local repo=$1 tag=$2 checksums_sha256=$3 asset=$4 binary=$5
    local dir="$lint_cache_dir/${repo##*/}/$tag"
    local base_url="https://github.com/$repo/releases/download/$tag"
    local asset_sha256
    fetch_verified "$base_url/checksums.txt" "$dir/checksums.txt" "$checksums_sha256"
    asset_sha256=$(listed_sha256 "$dir/checksums.txt" "$asset")
    fetch_verified "$base_url/$asset" "$dir/$asset" "$asset_sha256"
    # Extract on every run so a modified cached binary is replaced.
    tar -xzf "$dir/$asset" -C "$dir" "$binary"
    echo "$dir/$binary"
}

install_editorconfig_checker() {
    local platform="$lint_os-$lint_arch"
    [ "$lint_os" = darwin ] && platform="darwin-all"
    install_from_release editorconfig-checker/editorconfig-checker "$editorconfig_checker_version" \
        "$editorconfig_checker_sha256" "editorconfig-checker-$platform.tar.gz" "editorconfig-checker$lint_exe"
}

install_reviewdog() {
    local os arch
    case $lint_os in
        linux) os=Linux ;;
        darwin) os=Darwin ;;
        windows) os=Windows ;;
    esac
    arch=$lint_arch
    [ "$arch" = amd64 ] && arch=x86_64
    install_from_release reviewdog/reviewdog "$reviewdog_version" "$reviewdog_sha256" \
        "reviewdog_${reviewdog_version#v}_${os}_${arch}.tar.gz" "reviewdog$lint_exe"
}

# ktlint ships one platform-independent launcher with an embedded JAR. It needs Java.
install_ktlint() {
    local dest="$lint_cache_dir/ktlint/$ktlint_version/ktlint"
    fetch_verified "https://github.com/ktlint/ktlint/releases/download/$ktlint_version/ktlint" \
        "$dest" "$ktlint_sha256"
    chmod +x "$dest"
    echo "$dest"
}
