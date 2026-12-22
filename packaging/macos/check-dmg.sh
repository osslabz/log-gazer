#!/usr/bin/env bash
# usage: check-dmg.sh [--launch] <dmg> <version>   (full Maven version, e.g. 1.3.1-SNAPSHOT)
# --launch also starts the app and quits it; it needs a GPU, which CI runners lack.
set -euo pipefail
# shellcheck source=../common.sh source-path=SCRIPTDIR
source "$(dirname "$0")/../common.sh"

launch=
if [[ ${1:-} == --launch ]]; then
    launch=1
    shift
fi
[[ $# -eq 2 ]] || fail "usage: check-dmg.sh [--launch] <dmg> <version>"
dmg=$1 expected=$2
[[ -f $dmg ]] || fail "no such file: $dmg"

mnt=$(cd "$(mktemp -d)" && pwd -P)
attached=
pid=
cleanup() {
    [[ -z $pid ]] || kill -9 "$pid" 2>/dev/null || true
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

doc_type=CFBundleDocumentTypes:0
[[ $(plist_value "$doc_type:CFBundleTypeRole") == Viewer ]] || fail "$doc_type:CFBundleTypeRole is not Viewer"
# Alternate keeps Log Gazer in Open With without making it the double-click default.
[[ $(plist_value "$doc_type:LSHandlerRank") == Alternate ]] || fail "$doc_type:LSHandlerRank is not Alternate"
content_types=$(plist_value "$doc_type:LSItemContentTypes")
for type in public.log public.plain-text; do
    grep -qx "[[:space:]]*$type" <<<"$content_types" || fail "$doc_type:LSItemContentTypes lacks $type"
done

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

if [[ -n $launch ]]; then
    # Quitting must end the process; LogGazerApp.main works around a Liberica NIK run-loop hang.
    open -a "$app"
    for _ in {1..60}; do
        pid=$(pgrep -fx "$binary") && break
        sleep 0.5
    done
    [[ -n $pid ]] || fail "Log Gazer did not start"
    window_count() {
        osascript -l JavaScript -e "ObjC.import('CoreGraphics');
            const windows = ObjC.deepUnwrap(ObjC.castRefToObject(\$.CGWindowListCopyWindowInfo(\$.kCGWindowListOptionOnScreenOnly, 0)));
            windows.filter(w => w.kCGWindowOwnerPID === $pid).length"
    }
    for _ in {1..60}; do
        [[ $(window_count) -gt 0 ]] && break
        sleep 0.5
    done
    [[ $(window_count) -gt 0 ]] || fail "Log Gazer opened no window"
    osascript -e 'ignoring application responses' -e "tell application \"$app\" to quit" -e 'end ignoring'
    for _ in {1..20}; do
        kill -0 "$pid" 2>/dev/null || break
        sleep 0.5
    done
    ! kill -0 "$pid" 2>/dev/null || fail "Log Gazer kept running after quit"
    pid=
fi

echo "check-dmg: $dmg ok"
