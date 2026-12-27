package dev.logchange.core.infrastructure.query.file;

import dev.logchange.core.application.file.query.TarGzQuery;
import lombok.AccessLevel;
import lombok.CustomLog;
import lombok.RequiredArgsConstructor;
import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLConnection;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;

@CustomLog
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public class TarGzExtractor implements TarGzQuery {

    static final int MAX_REDIRECTS = 20;
    private static final Pattern ENVIRONMENT_VARIABLE = Pattern.compile("\\$\\{([^}]+)}");

    private final Path extractionPath;
    private final UnaryOperator<String> environment;

    public TarGzExtractor(Path extractionPath) {
        this(extractionPath, System::getenv);
    }

    @Override
    public Path get(String projectUrl, String projectInputDir, Map<String, String> headers) throws IOException {
        if (projectInputDir == null) {
            throw new IOException("input_dir is not set for project with url: " + projectUrl);
        }
        log.info("Starting download from URL: " + projectUrl);
        File tarGzFile = downloadFile(projectUrl, resolveHeaders(headers));
        log.info("Download completed. Extracting to: " + extractionPath.toString());
        return extractTarGz(tarGzFile, projectInputDir);
    }

    private File downloadFile(String projectUrl, Map<String, String> headers) throws IOException {
        URL url = new URL(projectUrl);
        File tempFile = Files.createTempFile("download", ".tar.gz").toFile();

        try (InputStream in = openStream(url, headers);
             FileOutputStream out = new FileOutputStream(tempFile)) {
            copyStreamWithProgress(in, out);
        }

        return tempFile;
    }

    private Map<String, String> resolveHeaders(Map<String, String> headers) throws IOException {
        Map<String, String> resolved = new HashMap<>();
        for (Map.Entry<String, String> header : headers.entrySet()) {
            resolved.put(header.getKey(), resolveHeader(header.getKey(), header.getValue()));
        }
        return resolved;
    }

    private String resolveHeader(String name, String template) throws IOException {
        if (template == null) {
            throw new IOException("Header " + name + " has no value");
        }

        Matcher matcher = ENVIRONMENT_VARIABLE.matcher(template);
        StringBuffer resolved = new StringBuffer();
        while (matcher.find()) {
            String value = environment.apply(matcher.group(1));
            if (value == null || value.isEmpty()) {
                throw new IOException("Environment variable " + matcher.group(1) + " used in header " + name + " is not set or empty");
            }
            matcher.appendReplacement(resolved, Matcher.quoteReplacement(value));
        }
        matcher.appendTail(resolved);

        // HttpURLConnection rejects such values too, but its exception message contains the whole value (secret)
        if (resolved.chars().anyMatch(Character::isISOControl)) {
            throw new IOException("Value of header " + name + " contains a line break or another control character");
        }
        return resolved.toString();
    }

    /**
     * Follows redirects on its own, because {@link HttpURLConnection} drops only the Authorization header when
     * it is redirected to another origin, so tokens in other headers (f.e. PRIVATE-TOKEN) would be sent there.
     */
    private InputStream openStream(URL projectUrl, Map<String, String> headers) throws IOException {
        URL url = projectUrl;
        for (int redirects = 0; redirects <= MAX_REDIRECTS; redirects++) {
            URLConnection connection = url.openConnection();
            // Java 8 sends malformed Accept header by default and GitLab API rejects it with HTTP status 406
            connection.setRequestProperty("Accept", "*/*");
            if (isSameHostAndPort(projectUrl, url)) {
                headers.forEach(connection::setRequestProperty);
            }

            if (!(connection instanceof HttpURLConnection)) {
                return connection.getInputStream();
            }

            HttpURLConnection httpConnection = (HttpURLConnection) connection;
            httpConnection.setInstanceFollowRedirects(false);
            int status = httpConnection.getResponseCode();
            if (status >= 400) {
                throw new IOException("Cannot download " + projectUrl + ", HTTP status: " + status
                        + ". Check url and headers (private repositories usually respond with 404 when token is missing or invalid)");
            }

            String location = status >= 300 ? httpConnection.getHeaderField("Location") : null;
            if (location == null) {
                return httpConnection.getInputStream();
            }
            URL target = new URL(url, location);
            if (!target.getProtocol().equals(url.getProtocol())) {
                throw new IOException("Redirect from " + projectUrl + " to another protocol (" + target.getProtocol() + ") is not allowed");
            }
            url = target;
        }
        throw new IOException("Too many redirects from " + projectUrl);
    }

    private boolean isSameHostAndPort(URL first, URL second) {
        return first.getHost().equalsIgnoreCase(second.getHost()) && getPort(first) == getPort(second);
    }

    private int getPort(URL url) {
        return url.getPort() == -1 ? url.getDefaultPort() : url.getPort();
    }

    private void copyStreamWithProgress(InputStream in, OutputStream out) throws IOException {
        byte[] buffer = new byte[10 * 1024];
        int bytesRead;
        int totalBytesRead = 0;
        int MB_LOG_STEP = 1024 * 1024;

        while ((bytesRead = in.read(buffer)) != -1) {
            out.write(buffer, 0, bytesRead);
            totalBytesRead += bytesRead;

            int currentChunk = totalBytesRead / MB_LOG_STEP;
            int previousChunk = (totalBytesRead - bytesRead) / MB_LOG_STEP;

            if (currentChunk > previousChunk) {
                log.info("Downloaded " + totalBytesRead + " bytes...");
            }
        }
    }

    private Path extractTarGz(File tarGzFile, String projectChangelogDir) throws IOException {
        try (FileInputStream fis = new FileInputStream(tarGzFile);
             GZIPInputStream gis = new GZIPInputStream(fis);
             TarArchiveInputStream tis = new TarArchiveInputStream(gis)) {

            String baseDir = extractBaseDirectory(tis);
            Path changelogDir = resolveInExtractionPath(baseDir + projectChangelogDir).toPath();
            extractEntries(tis, baseDir + projectChangelogDir);
            return changelogDir;
        } finally {
            log.info("Deleting downloaded archive file");
            boolean deleted = tarGzFile.delete();
            if (!deleted) {
                log.warn("Cannot delete downloaded archive file: " + tarGzFile.getAbsolutePath());
            }
        }
    }

    private String extractBaseDirectory(TarArchiveInputStream tis) throws IOException {
        TarArchiveEntry entry;

        while ((entry = tis.getNextEntry()) != null) {
            if (entry.isDirectory()) {
                return entry.getName();
            }
        }

        throw new IOException("Base directory not found in archive.");
    }

    private void extractEntries(TarArchiveInputStream tis, String changelogDirPath) throws IOException {
        System.out.println("Started extracting from " + changelogDirPath);
        TarArchiveEntry entry;

        while ((entry = tis.getNextEntry()) != null) {
            String entryName = entry.getName();

            if (entryName.startsWith(changelogDirPath)) {
                File outputFile = resolveInExtractionPath(entryName);

                if (entry.isDirectory()) {
                    createDirectoryIfNotExists(outputFile);
                } else {
                    extractFile(tis, outputFile);
                }

            }
        }
        log.info("Extraction completed successfully.");
    }

    // Returns File instead of Path, because Path rejects entry names that cannot be encoded in the current locale
    private File resolveInExtractionPath(String entryName) throws IOException {
        if (Arrays.asList(entryName.split("[/\\\\]")).contains("..")) {
            throw new IOException("Path in archive must not contain \"..\": " + entryName);
        }
        return new File(extractionPath.toFile(), entryName);
    }

    private void createDirectoryIfNotExists(File dir) {
        if (!dir.exists()) {
            dir.mkdirs();
            log.info("Created directory: " + dir.getAbsolutePath());
        }
    }

    private void extractFile(TarArchiveInputStream tis, File outputFile) throws IOException {
        createDirectoryIfNotExists(outputFile.getParentFile());

        try (FileOutputStream fos = new FileOutputStream(outputFile);
             BufferedOutputStream bos = new BufferedOutputStream(fos)) {
            byte[] buffer = new byte[1024];
            int len;

            while ((len = tis.read(buffer)) != -1) {
                bos.write(buffer, 0, len);
            }
            log.info("Extracted file: " + outputFile.getAbsolutePath());
        }
    }
}

