package com.sentinelops.common.messaging;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

public final class PlatformTopics {

    public static final String APPLICATION_LOGS = "application-logs";
    public static final String APPLICATION_METRICS = "application-metrics";
    public static final String TRACE_EVENTS = "trace-events";
    public static final String SERVICE_HEALTH = "service-health";
    public static final String INCIDENT_SIGNALS = "incident-signals";
    public static final String INCIDENT_EVENTS = "incident-events";
    public static final String RECOVERY_EVENTS = "recovery-events";
    public static final String ORDER_EVENTS = "order-events";

    private static final long DAY_MS = Duration.ofDays(1).toMillis();

    private PlatformTopics() {
    }

    public static String deadLetter(String topic) {
        return topic + ".dlq";
    }

    public static List<TopicSpec> specs() {
        List<TopicSpec> primary = List.of(
                new TopicSpec(APPLICATION_LOGS, 6, 3 * DAY_MS),
                new TopicSpec(APPLICATION_METRICS, 6, DAY_MS),
                new TopicSpec(TRACE_EVENTS, 6, 3 * DAY_MS),
                new TopicSpec(SERVICE_HEALTH, 3, DAY_MS),
                new TopicSpec(INCIDENT_SIGNALS, 3, 7 * DAY_MS),
                new TopicSpec(INCIDENT_EVENTS, 3, 14 * DAY_MS),
                new TopicSpec(RECOVERY_EVENTS, 3, 14 * DAY_MS),
                new TopicSpec(ORDER_EVENTS, 3, 7 * DAY_MS)
        );
        List<TopicSpec> all = new ArrayList<>();
        for (TopicSpec topic : primary) {
            all.add(topic);
            all.add(new TopicSpec(deadLetter(topic.name()), 3, 14 * DAY_MS));
        }
        return List.copyOf(all);
    }

    public record TopicSpec(String name, int partitions, long retentionMs) {
    }
}
