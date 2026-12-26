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

### Changed

- **BREAKING:** Moved all packages and the Maven group from `cc.asylum` to `io.iridium4j` (`cc.asylum.iridium.*` → `io.iridium4j.*`, `cc.asylum.forgery.*` → `io.iridium4j.forgery.*`). Migration: replace `cc.asylum.iridium` with `io.iridium4j` and `cc.asylum` with `io.iridium4j` in imports, dependency coordinates and `META-INF/services` file names.
- **BREAKING:** Renamed plugin IDs: `cc.asylum.iridium` → `io.iridium4j`, `iridium.component` → `io.iridium4j.component`, `iridium.extension` → `io.iridium4j.extension`. Migration: update the `plugins { }` blocks and version-catalog plugin entries.

### Deprecated

### Removed

### Fixed

### Security
