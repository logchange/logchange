<!-- @formatter:off -->
<!-- noinspection -->
<!-- Prevents auto format, for JetBrains IDE File > Settings > Editor > Code Style (Formatter Tab) > Turn formatter on/off with markers in code comments  -->

<!-- This file is automatically generate by logchange tool 🌳 🪓 => 🪵 -->
<!-- Visit https://github.com/logchange/logchange and leave a star 🌟 -->
<!-- !!! ⚠️ DO NOT MODIFY THIS FILE, YOUR CHANGES WILL BE LOST ⚠️ !!! -->


[1.21.1] - 2026-12-28
---------------------

### Added (1 change)

- Claude Code plugin that adds changelog entries and resolves conflicts in CHANGELOG.md. !869 ([Peter Zmilczak](https://github.com/marwin1991) @marwin1991)

### Fixed (2 changes)

- Gradle task `logchangeAggregate` aggregates changelogs of projects instead of making a release (@marwin1991)
- Fixed custom templates (version_summary_templates and changelog_templates) failing in CLI binaries and Docker image (@marwin1991)

### Dependency updates (2 changes)

- Upgraded logchange/valhalla from 1.14.4 to 1.15.0 ([logchange-bot](team@logchange.dev) @logchange-bot)
- Upgraded logchange/valhalla from 1.15.0 to 1.15.1 !865 ([Peter Zmilczak](https://github.com/marwin1991) @marwin1991)

### Other (3 changes)

- In the CI of logchange itself, a newer commit pushed to `main` or to a pull request cancels outdated runs of the previous one. Builds of releases are not cancelled. !866 ([Peter Zmilczak](https://github.com/marwin1991) @marwin1991)
- CI builds of logchange itself keep the Maven cache between version bumps, so they download less from Maven Central and fail less often with 429. !868 ([Peter Zmilczak](https://github.com/marwin1991) @marwin1991)
- README starts by saying what logchange does and that it works with any language. !867 ([Peter Zmilczak](https://github.com/marwin1991) @marwin1991)


