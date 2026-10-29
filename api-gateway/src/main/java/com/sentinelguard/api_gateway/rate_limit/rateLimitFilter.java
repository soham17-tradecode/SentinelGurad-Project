package com.sentinelguard.api_gateway.rate_limit;

import com.sentinelguard.api_gateway.security.securityEvent.securityEvent;
import com.sentinelguard.api_gateway.security.securityEventProducer;
import com.sentinelguard.api_gateway.security.threatDetectionService.threatDetectionService;
import com.sentinelguard.api_gateway.security.threatResponseService;
import com.sentinelguard.api_gateway.security.threatScore.threatScore;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Counter;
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
    private final MeterRegistry meterRegistry;


    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String clientIp = exchange.getRequest()
                .getRemoteAddress()
                .getAddress()
                .getHostAddress();


        if ("0:0:0:0:0:0:0:1".equals(clientIp)) {
            clientIp = "127.0.0.1";
        }

        boolean blocked = ipBlockService.isIpBlocked(clientIp);


        if (blocked) {
            Counter.builder("sentinel.gateway.requests.blocked").register(meterRegistry).increment();
            exchange.getResponse().setStatusCode(HttpStatus.FORBIDDEN);

            securityAuditService.logSecurityEvent("IP_BLOCKED", clientIp, exchange);
            return exchange.getResponse().setComplete();
        }

        boolean allowed = rateLimitService.isRequestAllowed(clientIp);
        if (allowed) {
            return chain.filter(exchange);
        }
        Counter.builder("sentinel.gateway.requests.rate_limited").register(meterRegistry).increment();
        exchange.getResponse().setStatusCode(HttpStatus.TOO_MANY_REQUESTS);

        securityEvent event = new securityEvent(
                "RATE_LIMIT_EXCEEDED",
                clientIp,
                exchange.getRequest().getMethod().name(),
                exchange.getRequest().getPath().value()
        );


        threatScore threatScore = threatDetectionService.detect(event);
        //block ip -->
        if ("CRITICAL".equals(threatScore.level()))
        {
            threatResponseService.blockIpTemporarily(clientIp);
            securityAuditService.logSecurityEvent("THREAT_CRITICAL",
                    clientIp,
                    exchange);
        }


        securityAuditService.logSecurityEvent("RATE_LIMIT_EXCEEDED",
                clientIp, exchange);
        securityEventProducer.publish(event);


        return exchange.getResponse().setComplete();

    }

    @Override
    public int getOrder() {
        return 0;
    }
}
