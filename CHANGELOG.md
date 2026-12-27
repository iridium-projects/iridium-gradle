# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project uses **Feature-driven Calendar Versioning** (`YY.RELEASE.PATCH`):

- **Releases are driven by completed features** — no fixed release dates or artificial deadlines.
- **Bugfixes can be released independently** by incrementing `PATCH` (`YY.RELEASE.PATCH`).
- **Breaking changes are documented transparently** under `### Changed` or `### Removed` with a `**BREAKING:**` prefix.
- **The release counter resets each calendar year** (e.g., `27.x.y` → `28.0.0`).

## [Unreleased]

### Added

- Initial `27.0.0` baseline and Feature-driven Calendar Versioning (`YY.RELEASE.PATCH`).
- Automatic Lombok wiring (`compileOnly`, `annotationProcessor`, `testCompileOnly`, `testAnnotationProcessor`) across all Java projects via `iridium.settings` (`iridium-conventions`), `iridium.java`, and deduplicated fallback wiring in `io.iridium4j`, `io.iridium4j.component`, and `io.iridium4j.extension`.
- `iridium.dev.debugHost` option (defaulting to `127.0.0.1`) on `iridiumDev` to configure the JDWP debugger bind address with IPv6 bracket formatting and validation.
- `iridium.openApi.allowedRemoteHosts` and `iridium.openApi.downloadTimeoutSeconds` (default `15`) DSL options on `iridiumGenerateOpenApi`.
- `-Piridium.local.groups` property on `iridium.settings` to opt additional Maven group prefixes into `mavenLocal()` resolution.
- `jackson-bom` (`2.22.4`) BOM import and `log4j-api`, `log4j-core`, and `log4j-slf4j2-impl` (`2.26.1`) constraints in `iridium-platform` and `iridium-catalog`.

### Changed

- **BREAKING:** Moved all packages and the Maven group from `cc.asylum` to `io.iridium4j` (`cc.asylum.iridium.*` → `io.iridium4j.*`, `cc.asylum.forgery.*` → `io.iridium4j.forgery.*`). Migration: replace `cc.asylum.iridium` with `io.iridium4j` and `cc.asylum` with `io.iridium4j` in imports, dependency coordinates and `META-INF/services` file names.
- **BREAKING:** Renamed plugin IDs: `cc.asylum.iridium` → `io.iridium4j`, `iridium.component` → `io.iridium4j.component`, `iridium.extension` → `io.iridium4j.extension`. Migration: update the `plugins { }` blocks and version-catalog plugin entries.
- **BREAKING:** `io.iridium4j` no longer auto-populates `project.repositories` when empty. Migration: declare repositories in `settings.gradle.kts` (via `iridium.settings` or `dependencyResolutionManagement`) or in `build.gradle.kts`.
- **BREAKING:** `iridium.settings` now defers fallback repository registration to `settingsEvaluated`, sets `repositoriesMode` as a convention (`PREFER_SETTINGS`), and scopes `mavenLocal()` to `io.iridium4j` and `iridium` (plus optional `-Piridium.local.groups`). Migration: declare an explicit `mavenLocal()` repository or pass `-Piridium.local.groups=<group>` if resolving non-Iridium artifacts from Maven Local.
- **BREAKING:** `io.iridium4j`, `io.iridium4j.component`, `io.iridium4j.extension`, and `iridium.java` now append `-Airidium.codegen.module=${project.group}:${project.path}:${project.name}` to `JavaCompile` tasks (when not already set), and `shadowJar` now fails if multiple classpath entries provide the same generated registrar (`*RegistrarGenerated.class`, `OpenApiMetadataGenerated.class`) or `META-INF/services/io.iridium4j.*` provider class.
- Replaced Gradle's `kotlin-dsl` plugin with `org.jetbrains.kotlin.jvm` (`2.4.21`) + `sam-with-receiver` targeting Kotlin 2.2 API/language versions with `kotlin.stdlib.default.dependency=false`.

### Deprecated

### Removed

### Fixed

- Fixed `shadowJar` fat JAR resource precedence so application resources (e.g. `src/main/resources/log4j2.xml`) override dependency defaults (`DuplicatesStrategy.EXCLUDE`) while preserving `META-INF/services/**` merging (`DuplicatesStrategy.INCLUDE` + `mergeServiceFiles()`).

### Security

- Upgraded managed runtime and build dependencies in `iridium-catalog` and `iridium-platform`: Jackson 2 (`2.22.4` via `jackson-bom`), Log4j (`2.26.1`), Undertow (`2.4.4.Final`), Swagger Core (`2.2.56`), Swagger Parser (`2.1.49`), Commons Lang3 (`3.22.0`), Shadow Gradle Plugin (`9.6.1`), and Kotlin (`2.4.21`).
- Stopped `io.iridium4j` from mutating `project.repositories` and scoped `iridium.settings` `mavenLocal()` resolution to `io.iridium4j`/`iridium` groups after user-declared repositories to mitigate local cache dependency hijacking and repository-order overrides.
- Bound `iridiumDev` JDWP debugger sockets to `127.0.0.1` by default (previously `*`) and rejected `debugHost` values containing whitespace, commas, control characters, or unmatched brackets.
- Added stable `-Airidium.codegen.module` compiler option wiring and a `shadowJar` duplicate registrar / `io.iridium4j.*` service provider check to prevent silent overwriting of auth middleware, validators, or routes in multi-module fat JARs.
- Hardened `iridiumGenerateOpenApi` by migrating process execution to Gradle `ExecOperations.javaexec`, applying connect/read download timeouts and optional `--allow-remote-host` forwarding, staging generated output in an isolated temp directory so failed runs leave `outputDir` untouched, refusing symlink traversal/overwrites and collisions with non-generated files, and restricting stale cleanup to generated files only.
