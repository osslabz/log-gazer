# Log Gazer (with JSON Log Support)

[![License](https://img.shields.io/github/license/osslabz/log-gazer)](LICENSE)
[![Build](https://img.shields.io/github/actions/workflow/status/osslabz/log-gazer/build-on-push.yml?branch=dev&label=build&logo=git)](https://github.com/osslabz/log-gazer/actions/workflows/build-on-push.yml)
[![GitHub Release](https://img.shields.io/github/v/release/osslabz/log-gazer)](https://github.com/osslabz/log-gazer/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/osslabz/log-gazer/total)](https://github.com/osslabz/log-gazer/releases)

Log Gazer is a desktop log viewer. It highlights log lines by level and pretty-prints JSON log lines, even when the file as a whole is not valid JSON.

## Features
- Opens plain files, ZIP files (`*.zip`), TAR files (`*.tar`) and GZ files (`*.gz`, `*.tar.gz`, `*.tgz`) directly
- Detects the log levels TRACE, DEBUG, INFO, WARN, ERROR and FATAL and highlights each line accordingly

## Installation

Each release ships one native binary per platform, built with GraalVM native-image. There is no Maven artifact and no JDK is needed to run it.

| Platform       | Archive                                        |
|----------------|------------------------------------------------|
| Linux x86_64   | `log-gazer-<version>-linux-x86_64.tar.gz`      |
| macOS arm64    | `log-gazer-<version>-osx-aarch_64.tar.gz`      |
| macOS x86_64   | `log-gazer-<version>-osx-x86_64.tar.gz`        |
| Windows x86_64 | `log-gazer-<version>-windows-x86_64.zip`       |

Download the archive for your platform from the [latest release](https://github.com/osslabz/log-gazer/releases/latest), unpack it and run the binary it contains:

```bash
tar xzf log-gazer-1.3.0-osx-aarch_64.tar.gz
./log-gazer-1.3.0-osx-aarch_64/log-gazer
```

On Windows the zip holds `log-gazer.exe` in the same layout. `log-gazer --version` prints the version and exits.

## Limitations
- The whole file is loaded and kept in memory. The viewer is not optimized for very large files.

## License

Apache License 2.0, see [LICENSE](LICENSE).
