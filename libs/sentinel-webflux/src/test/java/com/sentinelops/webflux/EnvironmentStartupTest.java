package com.sentinelops.webflux;

import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EnvironmentStartupTest {

    @Test
    void refusesToOpenAPortWithoutAnExplicitEnvironment() {
        assertThatThrownBy(() -> new SpringApplicationBuilder(WebFluxTestApplication.class)
                .profiles("audit")
                .properties("server.port=0")
                .run())
                .satisfies(error -> assertThat(messages(error)).anyMatch(message -> message.contains("SENTINELOPS_ENV")));
    }

    private static List<String> messages(Throwable error) {
        List<String> messages = new ArrayList<>();
        Throwable current = error;
        while (current != null) {
            if (current.getMessage() != null) {
                messages.add(current.getMessage());
            }
            current = current.getCause();
        }
        return messages;
    }
}
