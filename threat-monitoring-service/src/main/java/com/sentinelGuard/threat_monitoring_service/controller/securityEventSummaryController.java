package com.sentinelGuard.threat_monitoring_service.controller;

import com.sentinelGuard.threat_monitoring_service.dto.securityEventSummaryDto;
import com.sentinelGuard.threat_monitoring_service.entity.securityEventEntity;
import com.sentinelGuard.threat_monitoring_service.service.securityEventSearchService;
import com.sentinelGuard.threat_monitoring_service.service.securityEventSummaryService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/security-events")
public class securityEventSummaryController {
    private final securityEventSummaryService service;
    private final securityEventSearchService searchService;

    @GetMapping("/summary")
    public securityEventSummaryDto getSummary(@RequestParam(required = false) Long hours) {
        if (hours == null) return service.getSummary();
        if (hours <= 0 || hours >= 720) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Hours must be between 1 and 720");
        }
        return service.getSummary(hours);
    }

    // No eventType means return all event types; supplying it preserves the existing filter.
    @GetMapping
    public Page<securityEventEntity> getSecurityEvents(
            @RequestParam(required = false) String eventType,
            @PageableDefault(size = 20, sort = "receivedAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        if (eventType == null || eventType.isBlank()) {
            return searchService.searchAll(pageable);
        }
        return searchService.searchByEventType(eventType, pageable);
    }
}
