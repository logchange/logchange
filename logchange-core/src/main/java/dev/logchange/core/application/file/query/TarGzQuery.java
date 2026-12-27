package dev.logchange.core.application.file.query;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;

public interface TarGzQuery {
    Path get(String projectUrl, String projectInputDir, Map<String, String> headers) throws IOException;
}
