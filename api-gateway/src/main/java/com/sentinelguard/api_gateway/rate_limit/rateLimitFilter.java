package com.sentinelguard.api_gateway.rate_limit;

import com.sentinelguard.api_gateway.metrics.GatewayTrafficMetrics;
import com.sentinelguard.api_gateway.security.securityEvent.securityEvent;
import com.sentinelguard.api_gateway.security.securityEventProducer;
import com.sentinelguard.api_gateway.security.threatDetectionService.threatDetectionService;
import com.sentinelguard.api_gateway.security.threatResponseService;
import com.sentinelguard.api_gateway.security.threatScore.threatScore;
import io.micrometer.core.instrument.Timer;
import lombok.RequiredArgsConstructor;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component
@RequiredArgsConstructor
public class rateLimitFilter implements GlobalFilter, Ordered {
    private final rateLimitService rateLimitService;
    private final ipBlockService ipBlockService;
    private final securityAuditService securityAuditService;
    private final threatDetectionService threatDetectionService;
    private final threatResponseService threatResponseService;
    private final securityEventProducer securityEventProducer;
    private final GatewayTrafficMetrics gatewayTrafficMetrics;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String clientIp = "unknown";
        if (exchange.getRequest().getRemoteAddress() != null
                && exchange.getRequest().getRemoteAddress().getAddress() != null) {
            clientIp = exchange.getRequest().getRemoteAddress().getAddress().getHostAddress();
        }
        if ("0:0:0:0:0:0:0:1".equals(clientIp)) {
            clientIp = "127.0.0.1";
        }

        gatewayTrafficMetrics.recordRequest(exchange.getRequest().getMethod().name());
        Timer.Sample timerSample = gatewayTrafficMetrics.startTimer();
        final String sourceIp = clientIp;

        if (ipBlockService.isIpBlocked(sourceIp)) {
            gatewayTrafficMetrics.recordIpBlocked();
            exchange.getResponse().setStatusCode(HttpStatus.FORBIDDEN);
            securityAuditService.logSecurityEvent("IP_BLOCKED", sourceIp, exchange);
            return exchange.getResponse().setComplete()
                    .doFinally(signal -> gatewayTrafficMetrics.recordDuration(timerSample));
        }

        if (rateLimitService.isRequestAllowed(sourceIp)) {
            return chain.filter(exchange)
                    .doFinally(signal -> gatewayTrafficMetrics.recordDuration(timerSample));
        }

        gatewayTrafficMetrics.recordRateLimited();
        exchange.getResponse().setStatusCode(HttpStatus.TOO_MANY_REQUESTS);

        securityEvent event = new securityEvent(
                "RATE_LIMIT_EXCEEDED",
                sourceIp,
                exchange.getRequest().getMethod().name(),
                exchange.getRequest().getPath().value()
        );

        threatScore score = threatDetectionService.detect(event);
        if ("CRITICAL".equals(score.level())) {
            threatResponseService.blockIpTemporarily(sourceIp);
            securityAuditService.logSecurityEvent("THREAT_CRITICAL", sourceIp, exchange);
        }

        securityAuditService.logSecurityEvent("RATE_LIMIT_EXCEEDED", sourceIp, exchange);
        securityEventProducer.publish(event);

        return exchange.getResponse().setComplete()
                .doFinally(signal -> gatewayTrafficMetrics.recordDuration(timerSample));
    }

    @Override
    public int getOrder() {
        return 0;
    }
}
