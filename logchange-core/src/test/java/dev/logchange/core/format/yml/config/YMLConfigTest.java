package dev.logchange.core.format.yml.config;

import dev.logchange.core.domain.config.model.Config;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class YMLConfigTest {

    private static final String AGGREGATED_PROJECT = "aggregates:\n" +
            "  projects:\n" +
            "    - name: hofund\n" +
            "      url: https://example.com/hofund.tar.gz\n" +
            "      type: tar.gz\n" +
            "      input_dir: changelog\n";

    @Test
    void entryBannerIsEnabledWhenThereIsNoEntrySection() {
        // given:
        InputStream input = yml("changelog:\n  heading: Some heading\n");

        // when:
        Config config = YMLConfig.of(input).to();

        // then:
        assertTrue(config.isEntryBanner());
    }

    @Test
    void entryBannerIsEnabledWhenEntrySectionDoesNotDefineIt() {
        // given:
        InputStream input = yml("entry:\n  banner:\n");

        // when:
        Config config = YMLConfig.of(input).to();

        // then:
        assertTrue(config.isEntryBanner());
    }

    @Test
    void entryBannerIsEnabledWhenSetToTrue() {
        // given:
        InputStream input = yml("entry:\n  banner: true\n");

        // when:
        Config config = YMLConfig.of(input).to();

        // then:
        assertTrue(config.isEntryBanner());
    }

    @Test
    void entryBannerIsDisabledWhenSetToFalse() {
        // given:
        InputStream input = yml("entry:\n  banner: false\n");

        // when:
        Config config = YMLConfig.of(input).to();

        // then:
        assertFalse(config.isEntryBanner());
    }

    @Test
    void aggregatedProjectHeadersKeepUnresolvedEnvironmentVariables() {
        // given:
        InputStream input = yml(AGGREGATED_PROJECT + "      headers:\n        PRIVATE-TOKEN: ${GITLAB_TOKEN}\n");

        // when:
        Config config = YMLConfig.of(input).to();

        // then:
        assertEquals(Collections.singletonMap("PRIVATE-TOKEN", "${GITLAB_TOKEN}"),
                config.getAggregates().getProjects().get(0).getHeaders());
    }

    @Test
    void aggregatedProjectHasNoHeadersWhenTheyAreNotDefined() {
        // given:
        InputStream input = yml(AGGREGATED_PROJECT);

        // when:
        Config config = YMLConfig.of(input).to();

        // then:
        assertEquals(Collections.emptyMap(), config.getAggregates().getProjects().get(0).getHeaders());
    }

    @Test
    void unknownPropertyInEntrySectionDoesNotBreakConfig() {
        // given:
        InputStream input = yml("entry:\n  bannner: false\n");

        // when:
        Config config = YMLConfig.of(input).to();

        // then:
        assertTrue(config.isEntryBanner());
    }

    private InputStream yml(String content) {
        return new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8));
    }
}
