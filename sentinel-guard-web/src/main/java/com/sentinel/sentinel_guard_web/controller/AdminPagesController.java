package com.sentinel.sentinel_guard_web.controller;

import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;
import java.util.Map;

@Controller
@RequiredArgsConstructor
public class AdminPagesController {
    private final RestClient.Builder restClientBuilder;
    @Value("${sentinel.gateway.base-url:http://localhost:8080}")
    private String gatewayUrl;
    @Value("${sentinel.monitoring.base-url:http://localhost:8084}")
    private String monitoringUrl;

    @GetMapping("/security-events")
    public String securityEvents(HttpSession session, Model model) {
        identity(session, model);
        try {
            Map<String,Object> page = monitoring(session).get()
                    .uri("/api/security-events?page=0&size=100&sort=receivedAt,desc")
                    .retrieve().body(new ParameterizedTypeReference<>() {});
            model.addAttribute("events", page == null ? List.of() : page.getOrDefault("content", List.of()));
        } catch (RestClientException ex) {
            model.addAttribute("events", List.of());
            model.addAttribute("pageError", "Security events are temporarily unavailable. Check service status and account permissions.");
        }
        return "security-events";
    }

    @GetMapping("/ip-management")
    public String ipManagement(HttpSession session, Model model) {
        identity(session, model);
        try {
            Map<String,Object> result = gateway(session).get().uri("/admin/ip-blocks")
                    .retrieve().body(new ParameterizedTypeReference<>() {});
            model.addAttribute("ips", result == null ? List.of() : result.getOrDefault("ips", List.of()));
        } catch (RestClientException ex) {
            model.addAttribute("ips", List.of());
            model.addAttribute("pageError", "Manual blocklist is unavailable. Check API Gateway and account permissions.");
        }
        return "ip-management";
    }

    @PostMapping("/ip-management/block")
    public String blockIp(@RequestParam String ip, @RequestParam String reason,
                          HttpSession session, RedirectAttributes redirect) {
        if (!isAdmin(session)) return "redirect:/ip-management?forbidden";
        if (ip == null || ip.isBlank() || reason == null || reason.isBlank()) {
            redirect.addFlashAttribute("pageError", "IP address and reason are required.");
            return "redirect:/ip-management";
        }
        try {
            gateway(session).post().uri("/admin/ip-blocks/{ip}", ip.trim())
                    .body(Map.of("reason", reason.trim())).retrieve().toBodilessEntity();
            redirect.addFlashAttribute("pageMessage", "IP address blocked successfully.");
        } catch (RestClientException ex) {
            redirect.addFlashAttribute("pageError", "Block operation failed. Verify the IP and administrator permissions.");
        }
        return "redirect:/ip-management";
    }

    @PostMapping("/ip-management/unblock")
    public String unblockIp(@RequestParam String ip, @RequestParam String reason,
                            HttpSession session, RedirectAttributes redirect) {
        if (!isAdmin(session)) return "redirect:/ip-management?forbidden";
        if (ip == null || ip.isBlank() || reason == null || reason.isBlank()) {
            redirect.addFlashAttribute("pageError", "IP address and reason are required.");
            return "redirect:/ip-management";
        }
        try {
            gateway(session).method(HttpMethod.DELETE).uri("/admin/ip-blocks/{ip}", ip.trim())
                    .body(Map.of("reason", reason.trim())).retrieve().toBodilessEntity();
            redirect.addFlashAttribute("pageMessage", "Manual IP block removed successfully.");
        } catch (RestClientException ex) {
            redirect.addFlashAttribute("pageError", "Unblock operation failed. Verify the IP and administrator permissions.");
        }
        return "redirect:/ip-management";
    }

    @GetMapping("/audit-history")
    public String auditHistory(HttpSession session, Model model) {
        identity(session, model);
        try {
            List<Map<String,Object>> audits = monitoring(session).get().uri("/api/admin/ip-audit")
                    .retrieve().body(new ParameterizedTypeReference<>() {});
            model.addAttribute("audits", audits == null ? List.of() : audits);
        } catch (RestClientException ex) {
            model.addAttribute("audits", List.of());
            model.addAttribute("pageError", "Audit history is temporarily unavailable. Check service status and account permissions.");
        }
        return "audit-history";
    }

    private void identity(HttpSession session, Model model) {
        model.addAttribute("username", session.getAttribute("SG_USERNAME"));
        model.addAttribute("role", session.getAttribute("SG_ROLE"));
    }
    private boolean isAdmin(HttpSession session) { return "ROLE_ADMIN".equals(session.getAttribute("SG_ROLE")); }
    private RestClient gateway(HttpSession session) { return client(gatewayUrl, session); }
    private RestClient monitoring(HttpSession session) { return client(monitoringUrl, session); }
    private RestClient client(String baseUrl, HttpSession session) {
        Object token = session.getAttribute("SG_ACCESS_TOKEN");
        if (!(token instanceof String accessToken) || accessToken.isBlank())
            throw new IllegalStateException("Access token is missing.");
        return restClientBuilder.clone().baseUrl(baseUrl)
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken).build();
    }
}
