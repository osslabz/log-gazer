# shellcheck shell=bash
# Shared helpers for the packaging scripts. Source it; callers set -euo pipefail.

packaging_repo_root=$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)

# Names the calling script, so a failure reads "check-dmg: ...".
fail() {
    local script=${0##*/}
    echo "${script%.sh}: $*" >&2
    exit 1
}

release_version() {
    echo "${1%%-*}"
}

# Debian sorts "~" before the release, so a snapshot precedes its release.
deb_version() {
    echo "${1/-SNAPSHOT/~SNAPSHOT}"
}

copy_notices() {
    local dest=$1
    cp "$packaging_repo_root/LICENSE" "$packaging_repo_root/NOTICE" "$dest/"
    cp -R "$packaging_repo_root/licenses" "$dest/licenses"
}

# The macOS version a Mach-O binary needs (LC_BUILD_VERSION minos), which is what the app bundle must declare.
macos_minimum() {
    local minos
    minos=$(otool -l "$1" | awk '/LC_BUILD_VERSION/ { found = 1 } found && $1 == "minos" { print $2; exit }')
    [[ -n $minos ]] || fail "no LC_BUILD_VERSION minos in $1"
    echo "$minos"
}

# $1 is the binary, $2 the full Maven version it must report.
require_version() {
    local output
    output=$("$1" --version) || fail "log-gazer --version failed"
    [[ ${output%%$'\n'*} == "log-gazer $2" ]] || fail "--version first line is not 'log-gazer $2'"
}

# $2 names the license file where a platform calls it something else (Debian: copyright).
require_notices() {
    local dir=$1 license=${2:-LICENSE}
    [[ -f $dir/$license ]] || { echo "missing $license in $dir" >&2; return 1; }
    [[ -f $dir/NOTICE ]] || { echo "missing NOTICE in $dir" >&2; return 1; }
    [[ -d $dir/licenses && -n $(ls -A "$dir/licenses") ]] \
        || { echo "missing or empty licenses/ in $dir" >&2; return 1; }
}
