package com.sentinel.sentinel_guard_web.dashboard;

import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Controller
@RequiredArgsConstructor
public class DashboardController {
    private final RestClient.Builder restClientBuilder;

    @Value("${sentinel.gateway.base-url:http://localhost:8080}")
    private String gatewayUrl;
    @Value("${sentinel.monitoring.base-url:http://localhost:8084}")
    private String monitoringUrl;
    @Value("${sentinel.auth.base-url:http://localhost:8080}")
    private String authGatewayUrl;

    @GetMapping("/dashboard")
    public String dashboard(HttpSession session, Model model) {
        model.addAttribute("username", session.getAttribute("SG_USERNAME"));
        model.addAttribute("role", session.getAttribute("SG_ROLE"));
        String token = (String) session.getAttribute("SG_ACCESS_TOKEN");
        if (token == null || token.isBlank()) {
            model.addAttribute("dashboardError", "Your session has no access token. Please sign in again.");
            addDefaults(model);
            return "dashboard";
        }

        RestClient gateway = restClientBuilder.baseUrl(gatewayUrl)
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token).build();
        RestClient monitoring = restClientBuilder.baseUrl(monitoringUrl)
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token).build();

        long blockedRequests = 0;
        long totalEvents = 0;
        long manuallyBlockedIps = 0;
        List<Map<String, Object>> recentEvents = new ArrayList<>();
        List<Map<String, Object>> auditRecords = new ArrayList<>();
        boolean gatewayUp = false;
        boolean monitoringUp = false;

        try {
            Map<String, Object> metrics = gateway.get().uri("/admin/metrics/summary")
                    .retrieve().body(new ParameterizedTypeReference<>() {});
            if (metrics != null) {
                blockedRequests = number(metrics.get("blockedRequests")) + number(metrics.get("rateLimitedRequests"));
            }
            Map<String, Object> blocks = gateway.get().uri("/admin/ip-blocks")
                    .retrieve().body(new ParameterizedTypeReference<>() {});
            if (blocks != null) manuallyBlockedIps = number(blocks.get("count"));
            gatewayUp = true;
        } catch (RestClientException ex) {
            model.addAttribute("gatewayError", "Gateway metrics unavailable. Check API Gateway and its admin permissions.");
        }

        try {
            Map<String, Object> summary = monitoring.get().uri("/api/security-events/summary")
                    .retrieve().body(new ParameterizedTypeReference<>() {});
            if (summary != null) totalEvents = number(summary.get("totalEvents"));
            Map<String, Object> eventPage = monitoring.get().uri("/api/security-events?eventType=RATE_LIMIT_EXCEEDED&page=0&size=5")
                    .retrieve().body(new ParameterizedTypeReference<>() {});
            if (eventPage != null && eventPage.get("content") instanceof List<?> content) {
                for (Object item : content) if (item instanceof Map<?, ?> map) recentEvents.add(stringMap(map));
            }
            List<Map<String, Object>> audits = monitoring.get().uri("/api/admin/ip-audit")
                    .retrieve().body(new ParameterizedTypeReference<>() {});
            if (audits != null) auditRecords = audits.stream().limit(5).toList();
            monitoringUp = true;
        } catch (RestClientException ex) {
            model.addAttribute("monitoringError", "Threat Monitoring API unavailable or access denied. Check service status and JWT role.");
        }

        model.addAttribute("blockedRequests", blockedRequests);
        model.addAttribute("totalEvents", totalEvents);
        model.addAttribute("manuallyBlockedIps", manuallyBlockedIps);
        model.addAttribute("servicesUp", (gatewayUp ? 1 : 0) + (monitoringUp ? 1 : 0));
        model.addAttribute("servicesChecked", 2);
        model.addAttribute("gatewayUp", gatewayUp);
        model.addAttribute("monitoringUp", monitoringUp);
        model.addAttribute("recentEvents", recentEvents);
        model.addAttribute("auditRecords", auditRecords);
        return "dashboard";
    }

    private void addDefaults(Model model) {
        model.addAttribute("blockedRequests", 0);
        model.addAttribute("totalEvents", 0);
        model.addAttribute("manuallyBlockedIps", 0);
        model.addAttribute("servicesUp", 0);
        model.addAttribute("servicesChecked", 2);
        model.addAttribute("gatewayUp", false);
        model.addAttribute("monitoringUp", false);
        model.addAttribute("recentEvents", List.of());
        model.addAttribute("auditRecords", List.of());
    }

    private long number(Object value) {
        if (value instanceof Number n) return n.longValue();
        try { return Long.parseLong(String.valueOf(value)); }
        catch (Exception ignored) { return 0; }
    }

    private Map<String, Object> stringMap(Map<?, ?> map) {
        java.util.LinkedHashMap<String, Object> result = new java.util.LinkedHashMap<>();
        map.forEach((key, value) -> result.put(String.valueOf(key), value));
        return result;
    }
}
