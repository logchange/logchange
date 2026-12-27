package dev.logchange.cli.generate;

import dev.logchange.cli.LogchangeCliCommand;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import picocli.CommandLine;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * With profile native these tests also run inside a native image. Templates are evaluated using reflection,
 * so a class missing in the image fails the command or silently renders an empty value.
 */
class CustomTemplatesTest {

    private final StringWriter errors = new StringWriter();

    @TempDir
    private Path project;

    @BeforeEach
    void setUp() throws IOException {
        write("changelog/logchange-config.yml", """
                changelog:
                  templates:
                    version_summary_templates:
                      - path: summary.txt
                    changelog_templates:
                      - path: all.txt
                """);
        write("changelog/.templates/summary.txt", "");
        write("changelog/.templates/all.txt", "");
        write("changelog/archive-0.9.0.md", "Archived line");
        write("changelog/v1.0.0/release-date.txt", "2026-01-02");
        write("changelog/v1.0.0/001-added.yml", """
                title: First title
                type: added
                modules: [core]
                authors:
                  - name: Jane
                    nick: jane
                    url: https://example.com/jane
                merge_requests: [7]
                issues: [11, 12]
                links:
                  - name: docs
                    url: https://example.com/docs
                important_notes:
                  - Read me
                configurations:
                  - type: application.properties
                    action: add
                    key: some.key
                    default_value: "42"
                    description: Some description
                    more_info: Some info
                """);
        write("changelog/v1.0.0/002-fixed.yml", """
                title: Second title
                type: fixed
                authors:
                  - nick: joe
                """);
    }

    @Test
    void given_versionSummaryTemplate_when_generate_then_rendersFieldsOfVersion() throws IOException {
        // given
        write("changelog/.templates/summary.txt", """
                version: {{ version.version }} {{ version.version.value }} {{ version.releaseDateTime }}
                {% for group in version.entriesGroups %}
                {% if group.notEmpty %}
                group: {{ group.type.key }} {{ group.type.order }}
                {% for entry in group.entries %}
                title: {{ entry.title.value }}
                type: {{ entry.type.key }}
                {% for module in entry.modules %}
                module: {{ module.name }}
                {% endfor %}
                {% for author in entry.authors %}
                author: {{ author.name }}|{{ author.nick }}|{{ author.url }}
                {% endfor %}
                {% for mergeRequest in entry.mergeRequests %}
                merge request: {{ mergeRequest.value }}
                {% endfor %}
                {% for issue in entry.issues %}
                issue: {{ issue }}
                {% endfor %}
                {% for link in entry.links %}
                link: {{ link.name }}|{{ link.url }}
                {% endfor %}
                {% for note in entry.importantNotes %}
                note: {{ note.value }}
                {% endfor %}
                {% endfor %}
                {% endif %}
                {% endfor %}
                {% for c in version.configurations %}
                configuration: {{ c.type }}|{{ c.action.action }}|{{ c.key }}|{{ c.defaultValue }}|{{ c.description }}|{{ c.moreInfo }}
                {% endfor %}
                """);

        // when
        int exitCode = generate();

        // then
        assertThat(exitCode).isZero();
        assertThat(read("changelog/v1.0.0/summary.txt")).isEqualTo("""
                version: 1.0.0 1.0.0 2026-01-02
                group: added 1
                title: First title
                type: added
                module: core
                author: Jane|jane|https://example.com/jane
                merge request: 7
                issue: 11
                issue: 12
                link: docs|https://example.com/docs
                note: Read me
                group: fixed 5
                title: Second title
                type: fixed
                author: |joe|
                configuration: application.properties|add|some.key|42|Some description|Some info""");
    }

    @Test
    void given_changelogTemplate_when_generate_then_rendersVersionsAndArchives() throws IOException {
        // given
        write("changelog/.templates/all.txt", """
                {% for version in changelog.versions %}
                version: {{ version.version }}
                {% for entry in version.entries %}
                entry: {{ entry.title.value }}
                {% endfor %}
                {% endfor %}
                {% for archive in changelog.archives.archives %}
                archive: {{ archive.lines | join(',') }}
                {% endfor %}
                """);

        // when
        int exitCode = generate();

        // then
        assertThat(exitCode).isZero();
        assertThat(read("all.txt")).isEqualTo("""
                version: 1.0.0
                entry: First title
                entry: Second title
                archive: Archived line""");
    }

    @Test
    void given_templateUsingJinjaFeatures_when_generate_then_evaluatesThem() throws IOException {
        // given
        write("changelog/.templates/summary.txt", """
                {% macro bold(text, mark='**') %}{{ mark }}{{ text }}{{ mark }}{% endmacro %}
                filters: {{ 'added' | capitalize }} {{ [3, 1] | sort | join(',') }} {{ version.entries | length }}
                tests: {{ version is defined }} {{ missing is defined }} {{ 3 is odd }}
                functions:{% for i in range(3) %}{{ i }}{% endfor %}{{ type('text') }}
                loop:{% for entry in version.entries %}{{ loop.index }}/{{ loop.length }};{% endfor %}{{ bold('text') }}
                collections:{% set map = {'a': 1} %}{% for key, value in map.items() %}{{ key }}={{ value }};{% endfor %}{{ version.entries.size() }}
                map entries:{% for entry in {'b': 2, 'a': 1} | dictsort %}{{ entry.key }}={{ entry.value }};{% endfor %}{% for entry in namespace(c=3).items() %}{{ entry.key }}={{ entry.value }};{% endfor %}{{ fn:map_entry('d', 4).key }}
                text: {{ version.version.value.replace('.', '_') }} {{ version.version.value.startsWith('1.') }}
                date: {{ version.releaseDateTime.value.year }} {{ version.releaseDateTime.value.toLocalDate().dayOfMonth }}
                date parts: {{ version.releaseDateTime.value.month.value }} {{ version.releaseDateTime.value.dayOfWeek.value }} {{ version.releaseDateTime.value.toLocalDate().era.value }}
                other dates: {{ version.releaseDateTime.value.toLocalDateTime().year }} {{ today().year > 2000 }}
                """);

        // when
        int exitCode = generate();

        // then
        assertThat(exitCode).isZero();
        assertThat(read("changelog/v1.0.0/summary.txt")).isEqualTo("""
                filters: Added 1,3 2
                tests: true false true
                functions:012str
                loop:1/2;2/2;**text**
                collections:a=1;2
                map entries:a=1;b=2;c=3;d
                text: 1_0_0 true
                date: 2026 2
                date parts: 1 5 1
                other dates: 2026 true""");
    }

    @Test
    void given_templateWithSyntaxError_when_generate_then_reportsInvalidExpression() throws IOException {
        // given
        write("changelog/.templates/summary.txt", "{{ version version }}");

        // when
        int exitCode = generate();

        // then
        assertThat(exitCode).isOne();
        assertThat(errors.toString()).contains("Error parsing 'version version': syntax error at position");
    }

    private int generate() {
        return new CommandLine(new LogchangeCliCommand())
                .setErr(new PrintWriter(errors))
                .execute("generate",
                        "--path", project.toString(),
                        "--outputFile", project.resolve("CHANGELOG.md").toString());
    }

    private String read(String file) throws IOException {
        return Files.readString(project.resolve(file)).strip();
    }

    private void write(String file, String content) throws IOException {
        Path path = project.resolve(file);
        Files.createDirectories(path.getParent());
        Files.writeString(path, content);
    }
}
