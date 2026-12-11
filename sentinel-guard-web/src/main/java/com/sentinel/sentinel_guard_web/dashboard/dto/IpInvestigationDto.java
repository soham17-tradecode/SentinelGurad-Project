package com.sentinel.sentinel_guard_web.dashboard.dto;

import java.time.Instant;

/** Dashboard contract for investigating an IP block. */
public record IpInvestigationDto(
        String ipAddress,
        boolean blocked,
        String blockSource,
        String reason,
        Instant blockedAt,
        Instant expiresAt,
        String status,
        long relatedEventCount,
        Instant lastSeenAt
) {
}
