<!-- @formatter:off -->
<!-- noinspection -->
<!-- Prevents auto format, for JetBrains IDE File > Settings > Editor > Code Style (Formatter Tab) > Turn formatter on/off with markers in code comments  -->

<!-- This file is automatically generate by logchange tool 🌳 🪓 => 🪵 -->
<!-- Visit https://github.com/logchange/logchange and leave a star 🌟 -->
<!-- !!! ⚠️ DO NOT MODIFY THIS FILE, YOUR CHANGES WILL BE LOST ⚠️ !!! -->


[1.21.0] - 2026-12-27
---------------------

### Important notes

- Gradle plugin and libraries published on Maven Central now require Java 17 or newer
- Maven plugin has already required Java 17 since 1.19.4, nothing changes for its users
- CLI binaries (Homebrew, GitHub Releases) and Docker image do not need Java

### Added (1 change)

- Added support for authenticated urls (f.e. private repositories) in aggregate command by sending configured HTTP headers with values taken from environment variables #848 (@marwin1991)

### Changed (1 change)

- Raised minimum required Java version from 8 to 17 !853 (@marwin1991)

### Security (1 change)

- Aggregate command rejects archives with entries that would be extracted outside of the temporary directory (@marwin1991)

### Dependency updates (35 changes)

- Upgraded com.fasterxml.jackson.core:jackson-databind from 2.22.3 to 2.23.1 ([logchange-bot](team@logchange.dev) @logchange-bot)
- Upgraded com.fasterxml.jackson.dataformat:jackson-dataformat-yaml from 2.22.3 to 2.23.1 ([logchange-bot](team@logchange.dev) @logchange-bot)
- Upgraded com.google.cloud.tools:jib-maven-plugin from 3.5.2 to 3.5.4 ([logchange-bot](team@logchange.dev) @logchange-bot)
- Upgraded com.hubspot.jinjava:jinjava from 2.8.4 to 2.8.5 ([logchange-bot](team@logchange.dev) @logchange-bot)
- Upgraded com.squareup.okhttp3:mockwebserver from 5.5.0 to 5.5.1 ([logchange-bot](team@logchange.dev) @logchange-bot)
- Upgraded gradle/gradle from v8.14.5 to v8.14.7 ([logchange-bot](team@logchange.dev) @logchange-bot)
- Upgraded gradle/gradle from v8.14.7 to v8.14.9 ([logchange-bot](team@logchange.dev) @logchange-bot)
- Upgraded logchange/valhalla from 1.13.8 to 1.14.2 ([logchange-bot](team@logchange.dev) @logchange-bot)
- Upgraded logchange/valhalla from 1.14.2 to 1.14.3 ([logchange-bot](team@logchange.dev) @logchange-bot)
- Upgraded logchange/valhalla from 1.14.3 to 1.14.4 ([logchange-bot](team@logchange.dev) @logchange-bot)
- Upgraded org.apache.groovy:groovy-all from 5.1.3 to 5.1.5 ([logchange-bot](team@logchange.dev) @logchange-bot)
- Upgraded org.apache.maven:maven-artifact from 3.9.16 to 3.10.0 ([logchange-bot](team@logchange.dev) @logchange-bot)
- Upgraded org.apache.maven:maven-artifact from 3.10.0 to 3.10.2 ([logchange-bot](team@logchange.dev) @logchange-bot)
- Upgraded org.apache.maven:maven-artifact from 3.10.2 to 3.10.3 ([logchange-bot](team@logchange.dev) @logchange-bot)
- Upgraded org.apache.maven:maven-plugin-api from 3.9.16 to 3.10.0 ([logchange-bot](team@logchange.dev) @logchange-bot)
- Upgraded org.apache.maven:maven-plugin-api from 3.10.0 to 3.10.3 ([logchange-bot](team@logchange.dev) @logchange-bot)
- Upgraded org.apache.maven.plugin-tools:maven-plugin-annotations from 3.15.2 to 3.16.0 ([logchange-bot](team@logchange.dev) @logchange-bot)
- Upgraded org.apache.maven.plugins:maven-compiler-plugin from 3.15.0 to 3.16.0 ([logchange-bot](team@logchange.dev) @logchange-bot)
- Upgraded org.apache.maven.plugins:maven-failsafe-plugin from 3.5.6 to 3.6.1 ([logchange-bot](team@logchange.dev) @logchange-bot)
- Upgraded org.apache.maven.plugins:maven-plugin-plugin from 3.15.2 to 3.16.0 ([logchange-bot](team@logchange.dev) @logchange-bot)
- Upgraded org.apache.maven.plugins:maven-surefire-plugin from 3.5.6 to 3.6.1 ([logchange-bot](team@logchange.dev) @logchange-bot)
- Upgraded org.codehaus.plexus:plexus-interactivity-api from 1.6.0 to 1.6.1 ([logchange-bot](team@logchange.dev) @logchange-bot)
- Upgraded org.graalvm.buildtools:junit-platform-native from 1.1.14 to 1.1.20 ([logchange-bot](team@logchange.dev) @logchange-bot)
- Upgraded org.graalvm.buildtools:junit-platform-native from 1.1.20 to 1.1.21 ([logchange-bot](team@logchange.dev) @logchange-bot)
- Upgraded org.graalvm.buildtools:native-maven-plugin from 1.1.14 to 1.1.20 ([logchange-bot](team@logchange.dev) @logchange-bot)
- Upgraded org.graalvm.buildtools:native-maven-plugin from 1.1.20 to 1.1.21 ([logchange-bot](team@logchange.dev) @logchange-bot)
- Upgraded org.jacoco:jacoco-maven-plugin from 0.8.15 to 0.8.16 ([logchange-bot](team@logchange.dev) @logchange-bot)
- Upgraded org.mockito:mockito-core from 5.23.0 to 5.24.0 ([logchange-bot](team@logchange.dev) @logchange-bot)
- Upgraded org.mockito:mockito-core from 5.24.0 to 5.25.0 ([logchange-bot](team@logchange.dev) @logchange-bot)
- Upgraded org.pitest:pitest-maven from 1.30.0 to 1.31.1 ([logchange-bot](team@logchange.dev) @logchange-bot)
- Upgraded org.sonatype.central:central-publishing-maven-plugin from 0.11.0 to 0.12.0 ([logchange-bot](team@logchange.dev) @logchange-bot)
- Upgraded org.xmlunit:xmlunit-assertj3 from 2.13.0 to 2.14.0 ([logchange-bot](team@logchange.dev) @logchange-bot)
- Upgraded org.xmlunit:xmlunit-assertj3 from 2.14.0 to 2.14.1 ([logchange-bot](team@logchange.dev) @logchange-bot)
- Upgraded renovatebot/github-action from v46.3.7 to v46.3.15 ([logchange-bot](team@logchange.dev) @logchange-bot)
- Upgraded renovatebot/github-action from v46.3.6 to v46.3.7 ([logchange-bot](team@logchange.dev) @logchange-bot)

### Configuration changes

| Type: logchange-config.yml                                                                                                                                                                                                            |
| ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| <ul><li>Added `aggregates.projects[].headers` with default value: `{}`</li><li>Description: HTTP headers sent when downloading project archive, ${NAME} in header value is replaced with value of environment variable NAME</li></ul> |


