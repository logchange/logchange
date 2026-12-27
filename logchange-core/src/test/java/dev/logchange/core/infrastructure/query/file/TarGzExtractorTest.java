package dev.logchange.core.infrastructure.query.file;

import dev.logchange.core.application.file.query.TarGzQuery;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import okio.Buffer;
import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.GZIPOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;

@Timeout(10)
class TarGzExtractorTest {

    private static final Pattern VERSION_PATTERN = Pattern.compile("v\\d+\\.\\d+\\.\\d+");

    private static MockWebServer server;

    @BeforeEach
    public void init() {
        server = new MockWebServer();
    }

    @Test
    void testGetWithValidUrlAndInputDir() throws IOException {
        // given:
        File tempDir = Files.createTempDirectory("tmp").toFile();
        TarGzQuery tarGzQuery = new TarGzExtractor(tempDir.toPath());
        Path expectedPath = tempDir.toPath().resolve("logchange-main").resolve("changelog");

        byte[] archive = createSampleTarGz();
        server.enqueue(new MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "application/gzip")
                .setBody(new Buffer().write(archive)));
        try {
            server.start();
            String url = server.url("/archive/refs/heads/main.tar.gz").toString();

            // when:
            Path path = tarGzQuery.get(url, "changelog", Collections.emptyMap());

            // then:
            assertEquals(1, Objects.requireNonNull(tempDir.listFiles()).length);
            assertNotNull(path);
            assertTrue(path.toString().contains("changelog"));
            assertEquals(expectedPath, path);
            File changelogDir = path.toFile();
            assertTrue(changelogDir.isDirectory());
            assertEquals(3, Objects.requireNonNull(changelogDir.listFiles()).length);
            for (File file : Objects.requireNonNull(changelogDir.listFiles())) {
                if (file.isDirectory()) {
                    assertTrue(file.getName().equals("unreleased") || VERSION_PATTERN.matcher(file.getName()).matches(), "Unexpected dir: " + file.getName());
                    assertEquals(1, Objects.requireNonNull(file.listFiles()).length);
                } else {
                    assertEquals("logchange-config.yml", file.getName(), "Unexpected file: " + file.getName());
                }
            }
        } finally {
            // cleanup:
            deleteTmpDir(tempDir.toPath());
            server.shutdown();
        }
    }

    @Test
    void shouldThrowExceptionWithInvalidURL() throws IOException {
        // given:
        File tempDir = Files.createTempDirectory("tmp").toFile();
        TarGzQuery tarGzQuery = new TarGzExtractor(tempDir.toPath());
        String invalidURL = "invalidURL";

        // when-then:
        try {
            assertThrows(IOException.class, () -> tarGzQuery.get(invalidURL, "changelog", Collections.emptyMap()));
        } finally {
            // cleanup:
            tempDir.delete();
        }
    }

    @Test
    void shouldNotFindAnyFileWithInvalidChangelogInputDir() throws IOException {
        // given:
        File tempDir = Files.createTempDirectory("tmp").toFile();
        TarGzQuery tarGzQuery = new TarGzExtractor(tempDir.toPath());
        String invalidDir = "invalid_dir";

        byte[] archive = createSampleTarGz();
        server.enqueue(new MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "application/gzip")
                .setBody(new Buffer().write(archive)));

        // when-then:
        try {
            server.start();
            String url = server.url("/archive/refs/heads/main.tar.gz").toString();
            tarGzQuery.get(url, invalidDir, Collections.emptyMap());
            assertEquals(0, Objects.requireNonNull(tempDir.listFiles()).length);
        } finally {
            // cleanup:
            tempDir.delete();
            server.shutdown();
        }
    }

    @Test
    void shouldSendConfiguredHeadersWithResolvedEnvironmentVariables(@TempDir Path tempDir) throws Exception {
        // given:
        Map<String, String> headers = new HashMap<>();
        headers.put("Authorization", "Bearer ${GITHUB_TOKEN}");
        headers.put("X-Client", "logchange");
        enqueueArchive(server);

        try {
            server.start();

            // when:
            Path path = extractor(tempDir, "GITHUB_TOKEN", "a$1\\b").get(archiveUrl(), "changelog", headers);

            // then:
            RecordedRequest request = server.takeRequest();
            assertEquals("Bearer a$1\\b", request.getHeader("Authorization"));
            assertEquals("logchange", request.getHeader("X-Client"));
            assertTrue(path.resolve("logchange-config.yml").toFile().isFile());
        } finally {
            server.shutdown();
        }
    }

    @Test
    void shouldSendConfiguredAcceptHeaderInsteadOfDefaultOne(@TempDir Path tempDir) throws Exception {
        // given:
        enqueueArchive(server);
        enqueueArchive(server);

        try {
            server.start();

            // when:
            TarGzQuery extractor = extractor(tempDir, "TOKEN", "secret");
            extractor.get(archiveUrl(), "changelog", Collections.emptyMap());
            extractor.get(archiveUrl(), "changelog", Collections.singletonMap("Accept", "application/gzip"));

            // then:
            assertEquals("*/*", server.takeRequest().getHeader("Accept"));
            assertEquals("application/gzip", server.takeRequest().getHeader("Accept"));
        } finally {
            server.shutdown();
        }
    }

    @Test
    void shouldKeepHeadersOnRedirectWithinTheSameOrigin(@TempDir Path tempDir) throws Exception {
        // given:
        enqueueRedirect("/next.tar.gz");
        enqueueArchive(server);

        try {
            server.start();

            // when:
            extractor(tempDir, "TOKEN", "secret").get(archiveUrl(), "changelog", tokenHeader());

            // then:
            assertEquals("secret", server.takeRequest().getHeader("PRIVATE-TOKEN"));
            RecordedRequest redirected = server.takeRequest();
            assertEquals("/next.tar.gz", redirected.getPath());
            assertEquals("secret", redirected.getHeader("PRIVATE-TOKEN"));
        } finally {
            server.shutdown();
        }
    }

    @Test
    void shouldNotSendHeadersToAnotherPortAfterRedirect(@TempDir Path tempDir) throws Exception {
        // given:
        MockWebServer otherServer = new MockWebServer();
        enqueueArchive(otherServer);

        try {
            otherServer.start();
            enqueueRedirect(otherServer.url("/next.tar.gz").toString());
            server.start();

            // when:
            Path path = extractor(tempDir, "TOKEN", "secret").get(archiveUrl(), "changelog", tokenHeader());

            // then:
            assertEquals("secret", server.takeRequest().getHeader("PRIVATE-TOKEN"));
            assertNull(otherServer.takeRequest().getHeader("PRIVATE-TOKEN"));
            assertTrue(path.toFile().isDirectory());
        } finally {
            otherServer.shutdown();
            server.shutdown();
        }
    }

    @Test
    void shouldNotSendHeadersToAnotherHostAfterRedirect(@TempDir Path tempDir) throws Exception {
        // given:
        try {
            server.start(InetAddress.getByName("127.0.0.1"), 0);
            enqueueRedirect("http://localhost:" + server.getPort() + "/next.tar.gz");
            enqueueArchive(server);
            String url = "http://127.0.0.1:" + server.getPort() + "/main.tar.gz";

            // when:
            extractor(tempDir, "TOKEN", "secret").get(url, "changelog", tokenHeader());

            // then:
            assertEquals("secret", server.takeRequest().getHeader("PRIVATE-TOKEN"));
            assertNull(server.takeRequest().getHeader("PRIVATE-TOKEN"));
        } finally {
            server.shutdown();
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://localhost/next.tar.gz", "file:///next.tar.gz"})
    void shouldRejectRedirectToAnotherProtocol(String location, @TempDir Path tempDir) throws IOException {
        // given:
        enqueueRedirect(location);

        try {
            server.start();

            // when-then:
            assertThatThrownBy(() -> extractor(tempDir, "TOKEN", "secret").get(archiveUrl(), "changelog", tokenHeader()))
                    .isInstanceOf(IOException.class)
                    .hasMessageContaining("protocol");
        } finally {
            server.shutdown();
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {400, 401, 404, 500})
    void shouldFailWithStatusAndUrlWhenServerRespondsWithError(int status, @TempDir Path tempDir) throws IOException {
        // given:
        server.enqueue(new MockResponse().setResponseCode(status));

        try {
            server.start();

            // when-then:
            assertThatThrownBy(() -> extractor(tempDir, "TOKEN", "secret").get(archiveUrl(), "changelog", tokenHeader()))
                    .isInstanceOf(IOException.class)
                    .hasMessage("Cannot download " + archiveUrl() + ", HTTP status: " + status
                            + ". Check url and headers (private repositories usually respond with 404 when token is missing or invalid)");
        } finally {
            server.shutdown();
        }
    }

    @Test
    void shouldStopFollowingRedirectLoop(@TempDir Path tempDir) throws IOException {
        // given:
        for (int i = 0; i <= TarGzExtractor.MAX_REDIRECTS; i++) {
            enqueueRedirect("/main.tar.gz");
        }

        try {
            server.start();

            // when-then:
            assertThatThrownBy(() -> extractor(tempDir, "TOKEN", "secret").get(archiveUrl(), "changelog", tokenHeader()))
                    .isInstanceOf(IOException.class)
                    .hasMessageContaining("Too many redirects");
            assertEquals(TarGzExtractor.MAX_REDIRECTS + 1, server.getRequestCount());
        } finally {
            server.shutdown();
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"OTHER", "TOKEN"})
    void shouldFailWithVariableNameWhenVariableIsNotSetOrEmpty(String definedVariable, @TempDir Path tempDir) throws IOException {
        // given:
        enqueueArchive(server);

        try {
            server.start();

            // when-then:
            assertThatThrownBy(() -> extractor(tempDir, definedVariable, "").get(archiveUrl(), "changelog", tokenHeader()))
                    .isInstanceOf(IOException.class)
                    .hasMessageContaining("PRIVATE-TOKEN")
                    .hasMessageContaining("Environment variable TOKEN");
            assertEquals(0, server.getRequestCount());
        } finally {
            server.shutdown();
        }
    }

    @Test
    void shouldNotRevealHeaderValueWhenItContainsLineBreak(@TempDir Path tempDir) throws IOException {
        // given:
        enqueueArchive(server);

        try {
            server.start();

            // when-then:
            assertThatThrownBy(() -> extractor(tempDir, "TOKEN", "secret\n").get(archiveUrl(), "changelog", tokenHeader()))
                    .isInstanceOf(IOException.class)
                    .hasMessageContaining("PRIVATE-TOKEN")
                    .satisfies(e -> assertThat(e.toString()).doesNotContain("secret"));
        } finally {
            server.shutdown();
        }
    }

    @Test
    void shouldFailWhenHeaderHasNoValue(@TempDir Path tempDir) {
        // when-then:
        assertThatThrownBy(() -> extractor(tempDir, "TOKEN", "secret")
                .get("http://localhost/main.tar.gz", "changelog", Collections.singletonMap("PRIVATE-TOKEN", null)))
                .isInstanceOf(IOException.class)
                .hasMessageContaining("PRIVATE-TOKEN");
    }

    @Test
    void shouldReadArchiveFromFileUrl(@TempDir Path tempDir) throws IOException {
        // given:
        Path archive = Files.write(tempDir.resolve("main.tar.gz"), createSampleTarGz());

        // when:
        Path path = new TarGzExtractor(tempDir).get(archive.toUri().toString(), "changelog", Collections.emptyMap());

        // then:
        assertTrue(path.resolve("logchange-config.yml").toFile().isFile());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "logchange-main/changelog/../../../escaped.yml",
            "logchange-main/changelog/../../../extracted-sibling/escaped.yml",
            "logchange-main/changelog/..\\..\\..\\escaped.yml"
    })
    void shouldRejectEntryOutsideOfExtractionDirectory(String entryName, @TempDir Path tempDir) throws IOException {
        // given:
        Path extractionDir = Files.createDirectory(tempDir.resolve("extracted"));
        Path archive = Files.write(tempDir.resolve("main.tar.gz"), createTarGz("logchange-main/", entryName));

        // when-then:
        assertThatThrownBy(() -> new TarGzExtractor(extractionDir).get(archive.toUri().toString(), "changelog", Collections.emptyMap()))
                .isInstanceOf(IOException.class)
                .hasMessage("Path in archive must not contain \"..\": " + entryName);
        assertThat(extractionDir.resolve(entryName).normalize()).doesNotExist();
    }

    @Test
    void shouldRejectBaseDirectoryOutsideOfExtractionDirectory(@TempDir Path tempDir) throws IOException {
        // given:
        Path extractionDir = Files.createDirectory(tempDir.resolve("extracted"));
        Path archive = Files.write(tempDir.resolve("main.tar.gz"), createTarGz("../outside/"));

        // when-then:
        assertThatThrownBy(() -> new TarGzExtractor(extractionDir).get(archive.toUri().toString(), "changelog", Collections.emptyMap()))
                .isInstanceOf(IOException.class)
                .hasMessage("Path in archive must not contain \"..\": ../outside/changelog");
    }

    @Test
    void shouldFailWithIOExceptionWhenEntryNameIsNotValidPath(@TempDir Path tempDir) throws IOException {
        // given:
        String nameStoredInPaxHeader = "logchange-main/changelog/" + String.join("", Collections.nCopies(100, "a")) + "\0.yml";
        Path archive = Files.write(tempDir.resolve("main.tar.gz"), createTarGz("logchange-main/", nameStoredInPaxHeader));

        // when-then:
        assertThatThrownBy(() -> new TarGzExtractor(tempDir).get(archive.toUri().toString(), "changelog", Collections.emptyMap()))
                .isInstanceOf(IOException.class);
    }

    @Test
    void shouldFailWhenInputDirIsNotSet(@TempDir Path tempDir) throws IOException {
        // given:
        String url = Files.write(tempDir.resolve("main.tar.gz"), createSampleTarGz()).toUri().toString();

        // when-then:
        assertThatThrownBy(() -> new TarGzExtractor(tempDir).get(url, null, Collections.emptyMap()))
                .isInstanceOf(IOException.class)
                .hasMessage("input_dir is not set for project with url: " + url);
    }

    private TarGzQuery extractor(Path extractionPath, String variable, String value) {
        return new TarGzExtractor(extractionPath, Collections.singletonMap(variable, value)::get);
    }

    private Map<String, String> tokenHeader() {
        return Collections.singletonMap("PRIVATE-TOKEN", "${TOKEN}");
    }

    private String archiveUrl() {
        return server.url("/main.tar.gz").toString();
    }

    private void enqueueRedirect(String location) {
        server.enqueue(new MockResponse().setResponseCode(302).setHeader("Location", location));
    }

    private void enqueueArchive(MockWebServer target) throws IOException {
        target.enqueue(new MockResponse()
                .addHeader("Content-Type", "application/gzip")
                .setBody(new Buffer().write(createSampleTarGz())));
    }

    private byte[] createTarGz(String baseDirectory, String... files) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (TarArchiveOutputStream taos = new TarArchiveOutputStream(new GZIPOutputStream(baos))) {
            taos.setLongFileMode(TarArchiveOutputStream.LONGFILE_POSIX);
            writeDirectoryEntry(taos, baseDirectory);
            for (String file : files) {
                writeFileEntry(taos, file, "title: test".getBytes(StandardCharsets.UTF_8));
            }
        }
        return baos.toByteArray();
    }

    private byte[] createSampleTarGz() throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (GZIPOutputStream gzos = new GZIPOutputStream(baos);
             TarArchiveOutputStream taos = new TarArchiveOutputStream(gzos)) {

            taos.setLongFileMode(TarArchiveOutputStream.LONGFILE_POSIX);

            writeDirectoryEntry(taos, "logchange-main/");
            writeDirectoryEntry(taos, "logchange-main/changelog/");
            writeDirectoryEntry(taos, "logchange-main/changelog/unreleased/");
            writeDirectoryEntry(taos, "logchange-main/changelog/v1.0.0/");

            byte[] file = "title: test".getBytes(StandardCharsets.UTF_8);
            writeFileEntry(taos, "logchange-main/changelog/logchange-config.yml", file);
            writeFileEntry(taos, "logchange-main/changelog/unreleased/new-entry.yml", file);
            writeFileEntry(taos, "logchange-main/changelog/v1.0.0/old-entry.yml", file);
            taos.finish();
        }
        return baos.toByteArray();
    }

    private void writeDirectoryEntry(TarArchiveOutputStream taos, String name) throws IOException {
        TarArchiveEntry entry = new TarArchiveEntry(name);
        taos.putArchiveEntry(entry);
        taos.closeArchiveEntry();
    }

    private void writeFileEntry(TarArchiveOutputStream taos, String name, byte[] content) throws IOException {
        TarArchiveEntry entry = new TarArchiveEntry(name);
        entry.setSize(content.length);
        taos.putArchiveEntry(entry);
        taos.write(content);
        taos.closeArchiveEntry();
    }

    public void deleteTmpDir(Path directory) throws IOException {
        try (Stream<Path> paths = Files.walk(directory)) {
            paths.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.delete(path);
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            });
        }
    }
}
