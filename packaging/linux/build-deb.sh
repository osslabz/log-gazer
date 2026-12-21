#!/usr/bin/env bash
# usage: build-deb.sh <binary> <version> <outdir>   (full Maven version, e.g. 1.3.1-SNAPSHOT)
set -euo pipefail
# shellcheck source=../common.sh source-path=SCRIPTDIR
source "$(dirname "$0")/../common.sh"

[[ $# -eq 3 ]] || fail "usage: build-deb.sh <binary> <version> <outdir>"
binary=$1 version=$2 outdir=$3
[[ -f $binary ]] || fail "no such file: $binary"

linux_dir=$(dirname "$0")
arch=$(dpkg --print-architecture)
debver=$(deb_version "$version")

mkdir -p "$outdir"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
pkg="$work/pkg"

install -Dm755 "$binary" "$pkg/usr/bin/log-gazer"
install -Dm644 "$linux_dir/log-gazer.desktop" "$pkg/usr/share/applications/log-gazer.desktop"
mkdir -p "$pkg/usr/share/icons"
cp -R "$linux_dir/icons/hicolor" "$pkg/usr/share/icons/"
doc="$pkg/usr/share/doc/log-gazer"
mkdir -p "$doc"
copy_notices "$doc"
mv "$doc/LICENSE" "$doc/copyright"

# dpkg-shlibdeps insists on a debian/control in its working directory.
mkdir -p "$work/debian"
printf 'Source: log-gazer\n\nPackage: log-gazer\nArchitecture: any\n' > "$work/debian/control"
depends=$(cd "$work" && dpkg-shlibdeps -O -e"$pkg/usr/bin/log-gazer") || fail "dpkg-shlibdeps failed"
depends=${depends#shlibs:Depends=}
echo "build-deb: Depends: $depends" >&2

mkdir -p "$pkg/DEBIAN"
cat > "$pkg/DEBIAN/control" <<C
Package: log-gazer
Version: $debver
Architecture: $arch
Maintainer: osslabz <noreply@osslabz.net>
Section: utils
Priority: optional
Depends: $depends
Description: Desktop log file viewer
 Highlights log levels and formats JSON log lines.
C

deb="$outdir/log-gazer_${debver}_${arch}.deb"
dpkg-deb --root-owner-group --build "$pkg" "$deb" >&2 || fail "dpkg-deb failed"
echo "build-deb: $deb"
