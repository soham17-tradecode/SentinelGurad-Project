package com.sentinelguard.api_gateway.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/admin/metrics")
@RequiredArgsConstructor
public class gatewayMetricsController {
    private final MeterRegistry registry;

    @GetMapping("/summary")
    public Map<String, Double> summary() {
        return Map.of(
                "blockedRequests", count("sentinel.gateway.requests.blocked"),
                "rateLimitedRequests", count("sentinel.gateway.requests.rate_limited")
        );
    }

    private double count(String name) {
        Counter counter = registry.find(name).counter();
        return counter == null ? 0.0 : counter.count();
    }
}
