package com.sentinelops.common.messaging;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PlatformTopicsTest {

    @Test
    void manifestMatchesTheJavaContract() throws IOException {
        Path manifest = locateManifest();
        List<PlatformTopics.TopicSpec> declared = new ArrayList<>();
        for (String raw : Files.readAllLines(manifest)) {
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            String[] columns = line.split("\\s+");
            assertThat(columns).hasSizeGreaterThanOrEqualTo(3);
            declared.add(new PlatformTopics.TopicSpec(
                    columns[0],
                    Integer.parseInt(columns[1]),
                    Long.parseLong(columns[2])));
        }
        assertThat(declared).containsExactlyInAnyOrderElementsOf(PlatformTopics.specs());
    }

    @Test
    void deadLetterNamesStayOnTheOriginalTopic() {
        assertThat(PlatformTopics.deadLetter(PlatformTopics.APPLICATION_METRICS))
                .isEqualTo("application-metrics.dlq");
    }

    private static Path locateManifest() {
        Path fromModule = Path.of("..", "..", "infrastructure", "docker", "kafka", "topics.txt");
        if (Files.exists(fromModule)) {
            return fromModule;
        }
        Path fromRoot = Path.of("infrastructure", "docker", "kafka", "topics.txt");
        if (Files.exists(fromRoot)) {
            return fromRoot;
        }
        throw new IllegalStateException("topics.txt was not found from the working directory");
    }
}
