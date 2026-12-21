#!/usr/bin/env bash
# usage: build-dmg.sh <binary> <version> <arch: aarch64|x86_64> <outdir>
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
# shellcheck source=../common.sh source-path=SCRIPTDIR
source "$here/../common.sh"

[[ $# -eq 4 ]] || fail "usage: build-dmg.sh <binary> <version> <arch: aarch64|x86_64> <outdir>"
binary=$1 version=$2 arch=$3 outdir=$4
[[ -f $binary ]] || fail "no such file: $binary"
[[ $arch == aarch64 || $arch == x86_64 ]] || fail "arch is not aarch64 or x86_64: $arch"

work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
app="$work/stage/Log Gazer.app"
resources="$app/Contents/Resources"
mkdir -p "$app/Contents/MacOS" "$resources" "$outdir"

install -m 755 "$binary" "$app/Contents/MacOS/log-gazer"
cp "$packaging_repo_root/src/main/resources/icon/log-gazer.icns" "$resources/"
copy_notices "$resources"
# The bundle declares what the binary needs, so a Mac that cannot run it is refused at the Finder.
minimum=$(macos_minimum "$binary")
sed -e "s/@VERSION@/$(release_version "$version")/g" -e "s/@MIN_MACOS@/$minimum/g" \
    "$here/Info.plist" > "$app/Contents/Info.plist"
plutil -lint "$app/Contents/Info.plist"

# Ad-hoc signature: the bundle seals Info.plist and Resources, and Apple Silicon refuses unsigned code.
codesign --force --sign - "$app"
codesign --verify --strict "$app"

ln -s /Applications "$work/stage/Applications"
dmg="$outdir/log-gazer-$version-macos-$arch.dmg"
hdiutil create -volname "Log Gazer" -srcfolder "$work/stage" -ov -format UDZO "$dmg" >&2
echo "build-dmg: $dmg"
