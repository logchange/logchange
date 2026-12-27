package dev.logchange.gradle_plugin;

import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream;
import org.gradle.testkit.runner.GradleRunner;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.List;
import java.util.zip.GZIPOutputStream;

import static org.assertj.core.api.Assertions.assertThat;

class LogchangeGradlePluginTest {

    private static final String UNRELEASED_ENTRY = "title: Not released yet\ntype: added\n";

    @TempDir
    private Path projectDir;

    @BeforeEach
    void createProject() throws IOException {
        Files.createFile(projectDir.resolve("settings.gradle"));
        Files.writeString(projectDir.resolve("gradle.properties"), "org.gradle.jvmargs=" + getJacocoAgent());
        Files.writeString(projectDir.resolve("build.gradle"), """
                plugins {
                    id 'dev.logchange'
                }

                version = '9.9.9'

                tasks.register('printLogchangeTasks') {
                    def taskClasses = tasks.collectionSchema.elements
                            .findAll { it.name.startsWith('logchange') }
                            .collect { "task ${it.name}: ${it.publicType.concreteClass.simpleName}" }
                    doLast {
                        taskClasses.each { println it }
                    }
                }
                """);
    }

    @Test
    void shouldRegisterEachTaskWithItsOwnClass() {
        // when:
        String output = runGradle("printLogchangeTasks");

        // then:
        assertThat(output.lines().filter(line -> line.startsWith("task "))).containsExactlyInAnyOrder(
                "task logchangeAdd: AddChangelogEntryTask",
                "task logchangeExample: AddExampleChangelogEntryTask",
                "task logchangeArchive: ArchiveVersionTask",
                "task logchangeInit: InitTask",
                "task logchangeLint: LintChangelogTask",
                "task logchangeGenerate: GenerateChangelogTask",
                "task logchangeRelease: ReleaseVersionTask",
                "task logchangeAggregate: AggregateProjectsTask"
        );
    }

    @Test
    void shouldAggregateVersionWithoutReleasingUnreleasedEntries() throws IOException {
        // given:
        Path archive = projectDir.resolve("backend.tar.gz");
        createArchive(archive);

        Path changelogDir = projectDir.resolve("changelog");
        Path unreleasedEntry = changelogDir.resolve("unreleased").resolve("entry.yml");
        Files.createDirectories(unreleasedEntry.getParent());
        Files.writeString(unreleasedEntry, UNRELEASED_ENTRY);
        Files.writeString(changelogDir.resolve("logchange-config.yml"), """
                aggregates:
                  projects:
                    - name: backend
                      url: %s
                      type: tar.gz
                      input_dir: changelog
                """.formatted(archive.toUri().toURL()));

        // tasks resolve inputDir against the working directory (here: of the tests), not against the project directory
        Path inputDir = Path.of("").toAbsolutePath().relativize(changelogDir);
        Files.writeString(projectDir.resolve("build.gradle"), "logchange { inputDir = '" + inputDir + "' }", StandardOpenOption.APPEND);

        // when:
        runGradle("logchangeAggregate", "--aggregateVersion", "1.0.0");

        // then:
        assertThat(changelogDir.resolve("v1.0.0").resolve("version-summary.md")).content().contains("Entry of backend");
        assertThat(unreleasedEntry).hasContent(UNRELEASED_ENTRY);
    }

    private String runGradle(String... arguments) {
        return GradleRunner.create()
                .withGradleDistribution(new File(System.getProperty("gradle.distribution")).toURI())
                .withPluginClasspath(getPluginClasspath())
                .withProjectDir(projectDir.toFile())
                .withArguments(arguments)
                .build()
                .getOutput();
    }

    // plugin runs in the Gradle daemon, so without the agent its coverage would not be measured
    private String getJacocoAgent() {
        return ManagementFactory.getRuntimeMXBean().getInputArguments().stream()
                .filter(argument -> argument.startsWith("-javaagent:") && argument.contains("jacoco"))
                .findFirst()
                .orElse("");
    }

    private List<File> getPluginClasspath() {
        return Arrays.stream(System.getProperty("java.class.path").split(File.pathSeparator))
                .map(File::new)
                .filter(file -> !file.getName().matches("(gradle|groovy)-.*\\.jar"))
                .toList();
    }

    private void createArchive(Path archive) throws IOException {
        byte[] entry = "title: Entry of backend\ntype: added\n".getBytes(StandardCharsets.UTF_8);
        try (TarArchiveOutputStream tar = new TarArchiveOutputStream(new GZIPOutputStream(Files.newOutputStream(archive)))) {
            tar.putArchiveEntry(new TarArchiveEntry("backend-main/"));
            tar.closeArchiveEntry();

            TarArchiveEntry file = new TarArchiveEntry("backend-main/changelog/v1.0.0/entry.yml");
            file.setSize(entry.length);
            tar.putArchiveEntry(file);
            tar.write(entry);
            tar.closeArchiveEntry();
        }
    }
}
