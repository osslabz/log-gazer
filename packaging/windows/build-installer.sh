#!/usr/bin/env bash
# usage: build-installer.sh <exe> <version> <outdir>   (full Maven version, e.g. 1.3.1-SNAPSHOT)
set -euo pipefail
# shellcheck source=../common.sh source-path=SCRIPTDIR
source "$(dirname "$0")/../common.sh"

[[ $# -eq 3 ]] || fail "usage: build-installer.sh <exe> <version> <outdir>"
exe=$1 version=$2 outdir=$3
[[ -f $exe ]] || fail "no such file: $exe"
iscc="/c/Program Files (x86)/Inno Setup 6/ISCC.exe"
[[ -x $iscc ]] || fail "ISCC.exe not found at $iscc"

mkdir -p "$outdir"
stage=$(mktemp -d)
trap 'rm -rf "$stage"' EXIT

cp "$exe" "$stage/log-gazer.exe"
copy_notices "$stage"

# Inno Setup options start with "/", which MSYS would turn into a path.
MSYS_NO_PATHCONV=1 "$iscc" "/DAppVersion=$version" "/DSourceDir=$(cygpath -w "$stage")" \
    "/DOutDir=$(cygpath -w "$outdir")" "$(cygpath -w "$(dirname "$0")/log-gazer.iss")" >&2 \
    || fail "ISCC failed"

setup="$outdir/log-gazer-$version-windows-setup.exe"
[[ -f $setup ]] || fail "ISCC did not write $setup"
echo "build-installer: $setup"
