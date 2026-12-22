#!/usr/bin/env bash
# usage: check-deb.sh <deb> <version>   (full Maven version, e.g. 1.3.1-SNAPSHOT)
set -euo pipefail
# shellcheck source=../common.sh source-path=SCRIPTDIR
source "$(dirname "$0")/../common.sh"

[[ $# -eq 2 ]] || fail "usage: check-deb.sh <deb> <version>"
deb=$(realpath "$1") expected=$2
[[ -f $deb ]] || fail "no such file: $deb"

desktop=/usr/share/applications/log-gazer.desktop
mimeinfo_cache=/usr/share/applications/mimeinfo.cache

# dpkg's file trigger on /usr/share/applications runs update-desktop-database, no maintainer script needed.
offered_for_text() {
    grep -Eq '^text/plain=(.*;)?log-gazer\.desktop;' "$mimeinfo_cache" 2>/dev/null
}

sudo apt-get install -y "$deb" >&2 || fail "cannot install $deb"
# A failed check must not leave the package on a reused runner.
trap 'sudo apt-get remove -y log-gazer >/dev/null 2>&1 || true' EXIT
desktop-file-validate "$desktop" || fail "desktop file is invalid"
grep -qx 'Exec=log-gazer %F' "$desktop" || fail "desktop file does not pass files to log-gazer"
# Only text/plain: claiming text/x-log could make Log Gazer the default for .log files.
grep -qx 'MimeType=text/plain;' "$desktop" || fail "desktop file must offer exactly text/plain"
offered_for_text || fail "log-gazer.desktop not listed under text/plain in $mimeinfo_cache after install"

require_version log-gazer "$expected"

require_notices /usr/share/doc/log-gazer copyright 2>&1 || fail "license files missing in /usr/share/doc/log-gazer"
for size in 16 32 64 128 256 512; do
    [[ -f /usr/share/icons/hicolor/${size}x${size}/apps/log-gazer.png ]] || fail "${size}x${size} icon missing"
done

sudo apt-get remove -y log-gazer >&2 || fail "cannot remove log-gazer"
[[ ! -e /usr/bin/log-gazer ]] || fail "/usr/bin/log-gazer remains after removal"
[[ ! -e $desktop ]] || fail "desktop file remains after removal"
! offered_for_text || fail "log-gazer.desktop still listed under text/plain in $mimeinfo_cache after removal"

echo "check-deb: $deb ok"
