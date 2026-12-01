package com.sentinelops.common.messaging;

public final class ConsumerGroups {

    public static final String TELEMETRY_INGESTION = "telemetry-ingestion";
    public static final String MONITORING_DETECTION = "monitoring-detection";
    public static final String INCIDENT_LIFECYCLE = "incident-lifecycle";
    public static final String INCIDENT_NOTIFY = "incident-notify";
    public static final String RECOVERY_AUDIT = "recovery-audit";
    public static final String COMMERCE_NOTIFICATIONS = "commerce-notifications";

    private ConsumerGroups() {
    }
}
