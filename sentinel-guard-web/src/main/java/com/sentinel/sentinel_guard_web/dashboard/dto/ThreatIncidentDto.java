package com.sentinel.sentinel_guard_web.dashboard.dto;

import java.time.Instant;
import java.util.List;

/** Dashboard contract for an explainable correlated security incident. */
public record ThreatIncidentDto(
        String incidentId,
        String title,
        String severity,
        String status,
        String sourceIp,
        Instant firstSeenAt,
        Instant lastSeenAt,
        int correlatedEventCount,
        List<String> eventTypes,
        String detectionRuleId,
        String rationale,
        String responseAction
) {
}
