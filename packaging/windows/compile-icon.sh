#!/usr/bin/env bash
# usage: compile-icon.sh <outdir>   prints the forward-slash Windows path of the compiled icon resource
set -euo pipefail
# shellcheck source=../common.sh source-path=SCRIPTDIR
source "$(dirname "$0")/../common.sh"

[[ $# -eq 1 ]] || fail "usage: compile-icon.sh <outdir>"
outdir=$1
here=$(cd "$(dirname "$0")" && pwd)

# Version directories sort lexically in the SDK's own numbering, so the last one is the newest.
rcs=(/c/Program\ Files\ \(x86\)/Windows\ Kits/10/bin/*/x64/rc.exe)
rc=${rcs[${#rcs[@]}-1]}
[[ -f $rc ]] || fail "rc.exe not found under Windows Kits/10/bin/*/x64"

mkdir -p "$outdir"
# rc.exe resolves the .ico relative to the .rc, so compile from a copy next to it.
cp "$here/log-gazer.rc" "$here/log-gazer.ico" "$outdir/"
# MSYS rewrites a lone "/nologo" into a path; "//" survives the conversion.
(cd "$outdir" && "$rc" //nologo //fo log-gazer.res log-gazer.rc) >&2

cygpath -m "$outdir/log-gazer.res"
