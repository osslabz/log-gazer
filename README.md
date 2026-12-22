# Log Gazer

[![License](https://img.shields.io/github/license/osslabz/log-gazer)](LICENSE)
[![Build](https://img.shields.io/github/actions/workflow/status/osslabz/log-gazer/build-on-push.yml?branch=dev&label=build&logo=git)](https://github.com/osslabz/log-gazer/actions/workflows/build-on-push.yml)
[![GitHub Release](https://img.shields.io/github/v/release/osslabz/log-gazer)](https://github.com/osslabz/log-gazer/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/osslabz/log-gazer/total)](https://github.com/osslabz/log-gazer/releases)

Log Gazer is a desktop log viewer. It highlights log lines by level and formats JSON log lines, even when the file as a whole is not valid JSON.

## Features
- Opens plain files, ZIP files (`*.zip`), TAR files (`*.tar`) and GZ files (`*.gz`, `*.tar.gz`, `*.tgz`) directly
- Detects the log levels TRACE, DEBUG, INFO, WARN, ERROR and FATAL and highlights each line accordingly

## Installation

Each release ships one native package per platform, built with GraalVM native-image. No JDK is needed. The packages are not signed, so each system warns the first time you open the app. Download from the [latest release](https://github.com/osslabz/log-gazer/releases/latest).

On every system, Log Gazer appears under "Open with" for log and text files. It is never made the default app.

### macOS

Download `log-gazer-<version>-macos-aarch64.dmg` (Apple Silicon) or `log-gazer-<version>-macos-x86_64.dmg` (Intel). Open the dmg and drag `Log Gazer.app` onto `Applications`. The app needs macOS 15 or later, the macOS version the build runner uses.

The app is only ad-hoc signed. Open it once and let macOS refuse it. Then go to System Settings > Privacy & Security, choose "Open Anyway" and confirm.

An older `/Applications/log-gazer.app` has the same bundle id as `Log Gazer.app`. Remove it after installing the new one.

### Windows

Download `log-gazer-<version>-windows-setup.exe` and run it. Windows SmartScreen shows "Windows protected your PC". Choose "More info", then "Run anyway". The installer needs administrator rights and adds a Start menu entry and an uninstaller.

### Linux

Download `log-gazer_<version>_amd64.deb` and install it. It needs Ubuntu 24.04 or later, or Debian 13 or later, because of the library names:

```bash
sudo apt install ./log-gazer_<version>_amd64.deb
```

This adds `log-gazer` to the application menu and to `PATH`. Remove it with `sudo apt remove log-gazer`.

`log-gazer app.log other.log` opens each file in its own tab. `log-gazer --version` prints the version and exits. On Windows the app is a GUI program, so the version shows only when the output is redirected, for example `log-gazer --version | more`.

## Limitations
- The whole file is loaded and kept in memory. The viewer is not optimized for very large files.

## License

Apache License 2.0, see [LICENSE](LICENSE).
