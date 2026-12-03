# Build Configuration

This document explains the Maven build configuration for log-gazer, detailing the plugins used and how they interact during the build lifecycle.

## Prerequisites

- **JDK 21** (Temurin or Liberica NIK for native builds). Not a later one: on JDK 24+ Liberica
  NIK reports the image as dynamically linked, so AWT loads `libawt_lwawt.dylib` next to the
  binary and the macOS app dies on start. JavaFX stays on the 21 line for the same
  reason; its 25 class files need Java 23+.
- **Maven 3.9+**

## Build Extensions

### os-maven-plugin
**Version**: 1.7.1
**Purpose**: Detects the operating system and architecture at build time, setting the `os.detected.classifier` property.
**Usage**: The detected classifier is used by platform-specific assembly profiles to name distribution packages.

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
**Purpose**: Compiles Java source code to bytecode using Java 21.
**Configuration**: Uses the `maven.compiler.release` property set to Java 21.

### maven-surefire-plugin
**Version**: 3.5.4 (pinned in `pluginManagement`)
**Lifecycle Phase**: `test`
**Purpose**: Runs the JUnit Jupiter tests under `src/test/java`. Pinned so CI does not depend on the default of the runner's Maven version.
**Configuration**: The JavaFX tests start the real JavaFX toolkit and open windows, so they need a display; CI runs Maven under `xvfb-run` on Linux.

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
       └─> Compiles Java sources (Java 21)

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

4. PLATFORM PACKAGING (-Dcreate-os-specific-archive)
   └─> os-maven-plugin (extension)
       └─> Detects OS/architecture → sets classifier
           └─> maven-assembly-plugin
               └─> Creates platform-specific archive
                   └─> Packages native binary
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
- Passes `--enable-native-access=javafx.graphics`: JDK 24 and later warn when JavaFX glass loads its native library. JDK 21 does not warn, and its native-image accepts the flag.
- `src/main/resources/META-INF/native-image/net.osslabz/log-gazer/resource-config.json` registers the logback version properties in the legacy schema, because Liberica NIK 21 does not honor those two entries from `reachability-metadata.json`

This profile builds the binary only. Pass `-Dcreate-os-specific-archive` as well to pack it into an archive.

### Platform-specific Archive Profiles

These profiles activate when `-Dcreate-os-specific-archive` is passed on the command line and the OS matches. Maven ignores properties set inside the pom when activating profiles, so the native profile cannot switch them on.

#### os-specific-archive-windows
**Activation**: `create-os-specific-archive` property + Windows OS

#### maven-assembly-plugin
**Version**: 3.7.1
- Creates `.zip` archives
- Packages the `log-gazer*.exe` native binary, plus `LICENSE`, `NOTICE` and `licenses/`

#### create-os-specific-mac
**Activation**: `create-os-specific-archive` property + non-Windows OS (Linux, macOS)

#### maven-assembly-plugin
**Version**: 3.7.1
- Creates `.tar.gz` archives
- Packages the `log-gazer` native binary, plus `LICENSE`, `NOTICE` and `licenses/`

**Naming Convention**: `${project.artifactId}-${project.version}-${os.detected.classifier}`

## Common Build Commands

### Standard Build (uber JAR)
```bash
./mvnw clean package
```
Compiles the code and creates both the regular JAR and uber JAR.

### Native Image Build
```bash
./mvnw clean package -Pnative-graalvm-default-liberica-nik -Dcreate-os-specific-archive
```
Builds a native executable using GraalVM (requires Liberica NIK) and packs it into a platform-specific archive (`.zip` on Windows, `.tar.gz` on Linux/macOS). This is the command the release workflow runs. Leave out `-Dcreate-os-specific-archive` to build only the binary.

### Run with JavaFX Plugin
```bash
./mvnw javafx:run
```
Runs the application using the JavaFX Maven plugin.

### Release

A release is dispatched on `dev` (Actions -> release -> Run workflow, optionally with an
explicit `releaseVersion`). The workflow runs `release:prepare`, which verifies the build,
commits and tags the version and pushes `dev`; four runners then build the native binary from
that tag, smoke-test it with `--version` and run `archive-notices-check`, which fails the leg if
the archive lacks `LICENSE`, `NOTICE` or `licenses/`; the GitHub release is created with all four
archives once every leg has uploaded one; finally `main` fast-forwards to the tag.

No Maven artifact is released: `release:perform` never runs.

If a native leg fails, the tag and version commits are already pushed but `build-next-snapshot`
never runs: publish the next snapshot by dispatching `build-on-push` on `dev` by hand.

Rehearse the version locally, without touching the remote:

```bash
./mvnw -B release:prepare -DdryRun=true -Darguments=-DskipTests
```

## Key Properties

- `osslabz.java.version`: 21
- `mainClass`: net.osslabz.loggazer.LogGazerApp (native image, `javafx:run`)
- `jarMainClass`: net.osslabz.loggazer.AppStarter (JAR manifests)
- `project.build.outputTimestamp`: 2024-12-02T20:20:06Z (for reproducible builds)