package com.sentinel.sentinel_guard_web.dashboard.dto;

import java.time.Instant;
import java.util.Map;

/**
 * Response contract for the dashboard's API traffic analytics panel.
 * This DTO does not collect metrics by itself; populate it from gateway/Micrometer data.
 */
public record ApiTrafficSnapshot(
        Instant measuredAt,
        long totalRequests,
        long blockedRequests,
        long rateLimitedRequests,
        double requestsPerSecond,
        double p50LatencyMs,
        double p95LatencyMs,
        double p99LatencyMs,
        Map<String, Long> responsesByStatusClass
) {
}
