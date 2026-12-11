package com.sentinelguard.api_gateway.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Component;

/** Records bounded-cardinality API gateway traffic metrics. */
@Component
public class GatewayTrafficMetrics {

    private final MeterRegistry meterRegistry;

    public GatewayTrafficMetrics(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    public void recordRequest(String method) {
        // Keep labels bounded: HTTP methods are a small, known set.
        Counter.builder("sentinel.gateway.requests.total")
                .tag("method", normalizeMethod(method))
                .register(meterRegistry)
                .increment();
    }

    public void recordIpBlocked() {
        Counter.builder("sentinel.gateway.requests.blocked")
                .tag("reason", "ip_blocked")
                .register(meterRegistry)
                .increment();
    }

    public void recordRateLimited() {
        Counter.builder("sentinel.gateway.requests.blocked")
                .tag("reason", "rate_limit")
                .register(meterRegistry)
                .increment();
        Counter.builder("sentinel.gateway.requests.rate_limited")
                .register(meterRegistry)
                .increment();
    }

    public Timer.Sample startTimer() {
        return Timer.start(meterRegistry);
    }

    public void recordDuration(Timer.Sample sample) {
        if (sample == null) {
            return;
        }
        sample.stop(Timer.builder("sentinel.gateway.request.duration")
                .description("Time spent handling a request in the API gateway")
                .register(meterRegistry));
    }

    private String normalizeMethod(String method) {
        if (method == null) {
            return "OTHER";
        }
        return switch (method.toUpperCase()) {
            case "GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS", "HEAD" -> method.toUpperCase();
            default -> "OTHER";
        };
    }
}
