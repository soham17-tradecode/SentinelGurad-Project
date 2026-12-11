package com.sentinelguard.api_gateway.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/admin/metrics")
@RequiredArgsConstructor
public class gatewayMetricsController {
    private final MeterRegistry registry;

    @GetMapping("/summary")
    public Map<String, Object> summary() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("totalRequests", count("sentinel.gateway.requests.total"));
        result.put("blockedRequests", count("sentinel.gateway.requests.blocked"));
        result.put("rateLimitedRequests", count("sentinel.gateway.requests.rate_limited"));

        Timer timer = registry.find("sentinel.gateway.request.duration").timer();
        if (timer == null || timer.count() == 0) {
            result.put("averageLatencyMs", null);
            result.put("measuredRequests", 0L);
        } else {
            result.put("averageLatencyMs", timer.mean(java.util.concurrent.TimeUnit.MILLISECONDS));
            result.put("measuredRequests", timer.count());
        }
        return result;
    }

    private double count(String name) {
        // Counters may have bounded tags (method/reason), so sum all matching meters.
        return registry.find(name).counters().stream()
                .mapToDouble(Counter::count)
                .sum();
    }
}
