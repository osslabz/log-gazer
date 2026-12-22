#!/usr/bin/env bash
# usage: check-installer.sh <setup.exe> <version>   (full Maven version, e.g. 1.3.1-SNAPSHOT)
set -euo pipefail
# shellcheck source=../common.sh source-path=SCRIPTDIR
source "$(dirname "$0")/../common.sh"

# Normalised RMSE (0 identical, 1 opposite) of the shell icon against the source art at 32 px.
# The limit separates our icon (0 on CI) from a generic exe icon.
icon_rmse_limit=0.1
app_id='{6B0C1E52-6F3A-4C77-9E57-0F8E5B3A5C11}'

[[ $# -eq 2 ]] || fail "usage: check-installer.sh <setup.exe> <version>"
setup=$1 expected=$2
[[ -f $setup ]] || fail "no such file: $setup"

work=$(mktemp -d)
installed=
uninstall() {
    [[ -n $installed && -f $installed/unins000.exe ]] || return 0
    powershell -NoProfile -Command "Start-Process '$(cygpath -w "$installed/unins000.exe")' -ArgumentList '/VERYSILENT','/SUPPRESSMSGBOXES','/NORESTART' -Wait" || true
}
cleanup() {
    uninstall
    rm -rf "$work"
}
trap cleanup EXIT

# Start-Process -Wait: the installer is a GUI program, so bash would not wait for it.
install_log=$(cygpath -w "$work/install.log")
powershell -NoProfile -Command "\$p = Start-Process '$(cygpath -w "$setup")' -ArgumentList '/VERYSILENT','/SUPPRESSMSGBOXES','/NORESTART','/LOG=$install_log' -Wait -PassThru; exit \$p.ExitCode" \
    || { cat "$work/install.log" >&2 || true; fail "silent install failed"; }

installed="$(cygpath -u "$PROGRAMFILES")/Log Gazer"
exe="$installed/log-gazer.exe"
[[ -f $exe ]] || fail "log-gazer.exe missing in $installed"

# PE optional-header Subsystem: a console program (3) opens a console window next to the app.
pe_offset=$(od -An -tu4 -j60 -N4 "$exe" | tr -d ' ')
subsystem=$(od -An -tu2 -j$((pe_offset + 92)) -N2 "$exe" | tr -d ' ')
[[ $subsystem == 2 ]] || fail "log-gazer.exe has PE subsystem $subsystem, expected 2 (Windows GUI)"

require_version "$exe" "$expected"
require_notices "$installed" 2>&1 || fail "license files missing in $installed"

powershell -NoProfile -Command "if (-not (Test-Path \"\$env:ProgramData\\Microsoft\\Windows\\Start Menu\\Programs\\Log Gazer.lnk\")) { exit 1 }" \
    || fail "Start-menu shortcut 'Log Gazer.lnk' missing"
powershell -NoProfile -Command "if (-not (Test-Path 'HKLM:\\Software\\Microsoft\\Windows\\CurrentVersion\\Uninstall\\${app_id}_is1')) { exit 1 }" \
    || fail "uninstall registry key for $app_id missing"

powershell -NoProfile -Command "Add-Type -AssemblyName System.Drawing; [System.Drawing.Icon]::ExtractAssociatedIcon('$(cygpath -w "$exe")').ToBitmap().Save('$(cygpath -w "$work/exe-icon.png")')" \
    || fail "cannot extract the icon of $exe"
magick "$packaging_repo_root/src/main/resources/icon/icon-1024.png" -resize 32x32 "$work/expected-32.png"
# magick compare exits 1 when the images differ, so read the number from its output.
rmse=$(magick compare -metric RMSE "$work/exe-icon.png" "$work/expected-32.png" null: 2>&1 || true)
rmse=${rmse##*\(}
rmse=${rmse%\)*}
[[ $rmse =~ ^[0-9]+(\.[0-9]+)?([eE][-+]?[0-9]+)?$ ]] || fail "cannot read icon RMSE from: $rmse"
echo "check-installer: icon RMSE $rmse"
awk -v r="$rmse" -v limit="$icon_rmse_limit" 'BEGIN { exit !(r + 0 <= limit) }' \
    || fail "installed exe icon differs from the Log Gazer icon (RMSE $rmse, limit $icon_rmse_limit)"

uninstall
# The uninstaller re-launches itself from a temp copy, so the first process can exit before the files are gone.
for _ in {1..30}; do [[ -d $installed ]] || break; sleep 1; done
[[ ! -d $installed ]] || fail "install dir $installed still exists after uninstall"
installed=

echo "check-installer: $setup ok"
