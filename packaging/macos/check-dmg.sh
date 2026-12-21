#!/usr/bin/env bash
# usage: check-dmg.sh <dmg> <version>   (full Maven version, e.g. 1.3.1-SNAPSHOT)
set -euo pipefail
# shellcheck source=../common.sh source-path=SCRIPTDIR
source "$(dirname "$0")/../common.sh"

[[ $# -eq 2 ]] || fail "usage: check-dmg.sh <dmg> <version>"
dmg=$1 expected=$2
[[ -f $dmg ]] || fail "no such file: $dmg"

mnt=$(mktemp -d)
attached=
cleanup() {
    [[ -z $attached ]] || hdiutil detach "$mnt" -quiet || hdiutil detach -force "$mnt" -quiet || true
    rmdir "$mnt" 2>/dev/null || true
}
trap cleanup EXIT

hdiutil attach "$dmg" -mountpoint "$mnt" -nobrowse -readonly -quiet || fail "cannot attach $dmg"
attached=1

app="$mnt/Log Gazer.app"
[[ -d $app ]] || fail "Log Gazer.app missing"
codesign --verify --strict "$app" 2>/dev/null || fail "codesign verification failed"

plist="$app/Contents/Info.plist"
plist_value() { /usr/libexec/PlistBuddy -c "Print:$1" "$plist" 2>/dev/null || true; }
[[ $(plist_value CFBundleIdentifier) == net.osslabz.loggazer ]] || fail "CFBundleIdentifier is not net.osslabz.loggazer"
[[ $(plist_value CFBundleIconFile) == log-gazer ]] || fail "CFBundleIconFile is not log-gazer"

resources="$app/Contents/Resources"
[[ -f $resources/log-gazer.icns ]] || fail "Contents/Resources/log-gazer.icns missing"
require_notices "$resources" 2>&1 || fail "license files missing in Contents/Resources"

[[ -L $mnt/Applications && $(readlink "$mnt/Applications") == /Applications ]] \
    || fail "Applications is not a symlink to /Applications"

binary="$app/Contents/MacOS/log-gazer"
for key in CFBundleShortVersionString CFBundleVersion; do
    [[ $(plist_value "$key") == "$(release_version "$expected")" ]] || fail "$key is not $(release_version "$expected")"
done
minimum=$(macos_minimum "$binary")
[[ $(plist_value LSMinimumSystemVersion) == "$minimum" ]] || fail "LSMinimumSystemVersion is not the $minimum the binary needs"

# The architecture is the last part of the file name: log-gazer-<version>-macos-<arch>.dmg.
dmg_arch=${dmg##*-macos-}
dmg_arch=${dmg_arch%.dmg}
case $dmg_arch in
    aarch64) lipo_arch=arm64 ;;
    x86_64) lipo_arch=x86_64 ;;
    *) fail "cannot read the architecture from the name of $dmg" ;;
esac
[[ $(lipo -archs "$binary") == "$lipo_arch" ]] || fail "binary is not $lipo_arch, as the name of $dmg says"

require_version "$binary" "$expected"

echo "check-dmg: $dmg ok"
