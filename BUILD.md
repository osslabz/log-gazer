# Build Configuration

This document explains the Maven build configuration for log-gazer, detailing the plugins used and how they interact during the build lifecycle.

## Prerequisites

- **JDK 25** (Temurin or Liberica NIK for native builds). JavaFX is on the 27 line, which needs Java 25.
- **Maven 3.9+**

## Pinned Lifecycle Plugins

`pluginManagement` pins maven-clean-plugin 3.5.0, maven-resources-plugin 3.5.0,
maven-surefire-plugin 3.5.4, maven-install-plugin 3.2.0 and maven-deploy-plugin 3.2.0. Maven binds
these by itself with versions that come from the Maven running the build, and Debian's Maven binds
surefire 2.17, which finds no JUnit 5 tests.

## Core Build Plugins

The following plugins run during the build; most are bound to a standard Maven lifecycle phase.

### maven-compiler-plugin
**Version**: 3.13.0
**Lifecycle Phase**: `compile`
**Purpose**: Compiles Java source code to bytecode using Java 25.
**Configuration**: Uses the `maven.compiler.release` property set to Java 25.

### maven-surefire-plugin
**Version**: 3.5.4 (pinned in `pluginManagement`)
**Lifecycle Phase**: `test`
**Purpose**: Runs the JUnit Jupiter tests under `src/test/java`. Pinned so CI does not depend on the default of the runner's Maven version.
**Configuration**: The JavaFX tests start the real JavaFX toolkit and open windows, so they need a display; CI runs Maven under `xvfb-run` on Linux. The `argLine` starts with `@{argLine}`, which carries the JaCoCo agent, and grants native access (`--enable-native-access`) to the class path. The native profile adds `javafx.graphics`, which is a named module on Liberica NIK.

### maven-dependency-plugin
**Version**: 3.11.0
**Lifecycle Phase**: `generate-test-resources`
**Purpose**: Writes the runtime dependencies to `target/runtime-dependencies.txt`, which `ThirdPartyNoticesTest` checks against `NOTICE`.
**Rule**: A new runtime dependency needs a `NOTICE` entry (with its `groupId:artifactId`) and a license text in `licenses/`, or that test fails. The runtime module list in the `NOTICE` entry for the Java runtime is kept by hand: code that reaches a new JDK module needs that module's `legal/` directory copied into `licenses/runtime/legal/`.

### maven-jar-plugin
**Version**: 3.4.2
**Lifecycle Phase**: `package`
**Purpose**: Creates the project JAR file and configures its manifest.
**Key Configuration**:
- Sets `Main-Class` to `net.osslabz.loggazer.AppStarter`. The java launcher refuses a main class that extends `Application` while JavaFX is on the class path, so the JAR cannot start `LogGazerApp` directly.
- Adds default implementation entries (version, vendor, etc.)

### maven-shade-plugin
**Version**: 3.6.0
**Lifecycle Phase**: `package`
**Purpose**: Creates an uber/fat JAR containing all dependencies bundled together.
**Key Configuration**:
- Transforms the manifest to include the main class
- Produces a single executable JAR with all dependencies

### maven-release-plugin
**Version**: 3.3.1
**Lifecycle Phase**: none; invoked by the release workflow.
**Purpose**: Derives the next version from the conventional commit subjects since the last tag
(`conventional-commits-version-policy` 1.0.9), commits it, tags it `x.y.z` and pushes, then
leaves `dev` on the next snapshot. Release commits read like every other commit
(`chore(release): …`). `release:perform` is not used.

### javafx-maven-plugin
**Version**: 0.0.8
**Purpose**: Provides JavaFX-specific build and run capabilities.
**Configuration**: Configured with the main class for running the JavaFX application.

## Build Flow and Plugin Interactions

The plugins interact during the Maven build lifecycle in the following sequence:

```
1. COMPILE PHASE
   └─> maven-compiler-plugin
       └─> Compiles Java sources (Java 25)

2. PACKAGE PHASE
   ├─> maven-jar-plugin
   │   └─> Creates JAR with manifest (Main-Class, Implementation entries)
   │
   └─> maven-shade-plugin
       └─> Creates uber JAR with all dependencies bundled
           └─> References Main-Class from manifest

3. NATIVE IMAGE (native-graalvm-default-liberica-nik profile)
   └─> native-maven-plugin (GraalVM)
       └─> Compiles uber JAR to native binary during package phase

4. PLATFORM PACKAGING (outside Maven, packaging/ scripts)
   └─> build script wraps the native binary into a dmg, installer or deb
       └─> check script installs it (the dmg: mounts it) and verifies it
```

## Profiles

### native-graalvm-default-liberica-nik

**Purpose**: Builds a GraalVM native image of the application using Liberica NIK.

#### native-maven-plugin
**Version**: 0.11.3
**Lifecycle Phase**: `package`
**Purpose**: Compiles the application to a native executable using GraalVM's ahead-of-time compilation.
**Key Configuration**:
- Uses `compile-no-fork` goal
- Fallback mode disabled (fails if native compilation fails)
- Sets `-Djava.awt.headless=false` for JavaFX support
- Passes `--enable-native-access=javafx.graphics`: JDK 24 and later warn when JavaFX glass loads its native library.
- `src/main/resources/META-INF/native-image/net.osslabz/log-gazer/resource-config.json` registers the logback version properties in the legacy schema, because Liberica NIK 21 did not honor those two entries from `reachability-metadata.json`. Not re-checked on NIK 25

This profile builds the binary only, `target/log-gazer` (`target/log-gazer.exe` on Windows). The `packaging/` scripts turn it into a package.

### windows-icon-resource

**Activation**: the `windows.icon.res` property, for example `-Dwindows.icon.res=C:/path/log-gazer.res`.
**Purpose**: Passes the compiled icon resource to the native linker (`-H:NativeLinkerOption`), so `log-gazer.exe` carries the Log Gazer icon. `packaging/windows/compile-icon.sh <outdir>` compiles `log-gazer.rc` with the Windows SDK's `rc.exe` and prints the path to pass. Pass the property together with the native profile. Maven ignores properties set inside the pom when activating profiles, so it has to come from the command line.

## Packaging

The `packaging/` scripts run after the native build. Each platform has a build script that makes the package and a check script that installs it (the dmg: mounts it) and fails if something is wrong. The usage of each is in line 2 of the script. `<version>` is the full Maven version, for example `1.3.1-SNAPSHOT`. `packaging/common.sh` holds what they share.

| Platform | Package | Build script | Check script |
|----------|---------|--------------|--------------|
| macOS | `log-gazer-<version>-macos-aarch64.dmg`, `log-gazer-<version>-macos-x86_64.dmg` | `macos/build-dmg.sh` | `macos/check-dmg.sh` |
| Windows | `log-gazer-<version>-windows-setup.exe` | `windows/build-installer.sh` | `windows/check-installer.sh` |
| Linux | `log-gazer_<version>_amd64.deb` | `linux/build-deb.sh` | `linux/check-deb.sh` |

- **macOS**: `build-dmg.sh <binary> <version> <aarch64|x86_64> <outdir>` stages `Log Gazer.app` from `Info.plist`, the icns icon and the notices, signs it ad hoc and writes the dmg with an `Applications` link. Needs `codesign`, `plutil` and `hdiutil`, so it runs on a Mac only. `LSMinimumSystemVersion` is the `minos` of the binary (`otool -l`), 15.0 on the CI runner. `check-dmg.sh` mounts the dmg and checks the signature, bundle id, versions, that minimum, the architecture, icon, notices and the `--version` output.
- **Windows**: `build-installer.sh <exe> <version> <outdir>` runs Inno Setup (`log-gazer.iss`) from its default install path. The installer installs per machine under `Program Files\Log Gazer` and adds a Start menu entry and an uninstaller. `check-installer.sh` installs silently, checks the files, the shortcut, the uninstall registry key and the `--version` output, compares the icon of the installed exe with the source art (ImageMagick, RMSE limit 0.1), then uninstalls.
- **Linux**: `build-deb.sh <binary> <version> <outdir>` builds the deb with `dpkg-deb` and fills `Depends` with `dpkg-shlibdeps`. It installs the binary to `/usr/bin`, a desktop file and the hicolor icons, and the notices to `/usr/share/doc/log-gazer` (`LICENSE` as `copyright`). A snapshot version becomes `~SNAPSHOT`, so it sorts before the release. `check-deb.sh` installs the deb with `sudo apt-get`, validates the desktop file, checks the `--version` output, notices and icons, then removes it.

The packages are not signed. macOS gets an ad-hoc signature only because Apple Silicon refuses unsigned code.

### Building a macOS package locally

```bash
./mvnw clean package -Pnative-graalvm-default-liberica-nik
packaging/macos/build-dmg.sh target/log-gazer 1.3.1-SNAPSHOT aarch64 /tmp/package
packaging/macos/check-dmg.sh /tmp/package/log-gazer-1.3.1-SNAPSHOT-macos-aarch64.dmg 1.3.1-SNAPSHOT
```

Use the version of the pom and `x86_64` on an Intel Mac. The check only runs `--version` and does not open a window, so start the app from the mounted dmg by hand before a release.

### Intel runner

The `macos-15-intel` leg passes `-Dprism.order=sw` to the Maven build. The JavaFX 25 Metal pipeline in the Liberica NIK aborts on that runner's virtual GPU (JDK-8375466), and the flag makes the JavaFX tests use the software pipeline. Drop it once a NIK ships JavaFX 26 or later.

### Native-image metadata

`src/main/resources/META-INF/native-image/net.osslabz/log-gazer/reachability-metadata.json` includes JNI entries for `com.sun.glass.ui.mac.MacAccessible` and its nested types. JavaFX calls them from native code on accessibility queries, and without them VoiceOver gets no answer from the native build.

## Common Build Commands

### Standard Build (uber JAR)
```bash
./mvnw clean package
```
Compiles the code and creates both the regular JAR and uber JAR.

### Native Image Build
```bash
./mvnw clean package -Pnative-graalvm-default-liberica-nik
```
Builds a native executable using GraalVM (requires Liberica NIK). The release workflow runs this command and then the packaging scripts, see Packaging.

### Run with JavaFX Plugin
```bash
./mvnw javafx:run
```
Runs the application using the JavaFX Maven plugin.

### Release

A release is dispatched on `dev` (Actions -> release -> Run workflow, optionally with an
explicit `releaseVersion`). The workflow runs `release:prepare`, which verifies the build,
commits and tags the version and pushes `dev`. Four runners (`macos-15`, `macos-15-intel`,
`windows-latest`, `ubuntu-24.04`) then build the native binary from that tag, make the package
with the build script and run the check script on it, which installs the package and fails the
leg if it is broken. Each leg uploads its package as `package-<os>`. The GitHub release is created
with all four packages once every leg has uploaded one. Finally `main` fast-forwards to the tag.

No Maven artifact is released: `release:perform` never runs.

If a native leg fails, the tag and version commits are already pushed but `build-next-snapshot`
never runs: publish the next snapshot by dispatching `build-on-push` on `dev` by hand.

Rehearse the version locally, without touching the remote:

```bash
./mvnw -B release:prepare -DdryRun=true -Darguments=-DskipTests
```

## Key Properties

- `osslabz.java.version`: 25
- `mainClass`: net.osslabz.loggazer.LogGazerApp (native image, `javafx:run`)
- `jarMainClass`: net.osslabz.loggazer.AppStarter (JAR manifests)
- `project.build.outputTimestamp`: 2024-12-02T20:20:06Z (for reproducible builds)