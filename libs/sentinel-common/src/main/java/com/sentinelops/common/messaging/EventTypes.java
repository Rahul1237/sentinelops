package com.sentinelops.common.messaging;

public final class EventTypes {

    public static final String LOG_RECORDED = "log.recorded.v1";
    public static final String METRIC_OBSERVED = "metric.observed.v1";
    public static final String TRACE_RECORDED = "trace.recorded.v1";
    public static final String HEALTH_REPORTED = "health.reported.v1";
    public static final String INCIDENT_SIGNAL_RAISED = "incident.signal.raised.v1";
    public static final String INCIDENT_OPENED = "incident.opened.v1";
    public static final String INCIDENT_ACKNOWLEDGED = "incident.acknowledged.v1";
    public static final String INCIDENT_RESOLVED = "incident.resolved.v1";
    public static final String RECOVERY_REQUESTED = "recovery.requested.v1";
    public static final String RECOVERY_COMPLETED = "recovery.completed.v1";
    public static final String ORDER_PLACED = "order.placed.v1";

    private EventTypes() {
    }
}
