package com.sentinel.sentinel_guard_web.controller;

import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

@RestController
public class securityEventStreamProxyController {

    private static final ExecutorService STREAM_EXECUTOR = Executors.newCachedThreadPool(r -> {
        Thread thread = new Thread(r, "sentinel-dashboard-sse-proxy");
        thread.setDaemon(true);
        return thread;
    });

    private final RestClient restClient;
    private final String monitoringBaseUrl;

    public securityEventStreamProxyController(
            RestClient restClient,
            @Value("${sentinel.threat-monitoring.base-url:http://localhost:8084}") String monitoringBaseUrl) {
        this.restClient = restClient;
        this.monitoringBaseUrl = monitoringBaseUrl;
    }

    @GetMapping(value = "/dashboard/events/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(HttpSession session) {
        Object role = session.getAttribute("SG_ROLE");
        Object token = session.getAttribute("SG_ACCESS_TOKEN");

        if (!(("ROLE_ADMIN".equals(role)) || ("ROLE_USER".equals(role)))
                || !(token instanceof String accessToken) || accessToken.isBlank()) {
            throw new org.springframework.web.server.ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Authenticated user session required");
        }

        SseEmitter emitter = new SseEmitter(0L);
        AtomicBoolean connected = new AtomicBoolean(true);
        emitter.onCompletion(() -> connected.set(false));
        emitter.onTimeout(() -> connected.set(false));
        emitter.onError(error -> connected.set(false));

        STREAM_EXECUTOR.execute(() -> proxyStream(accessToken, emitter, connected));
        return emitter;
    }

    private void proxyStream(String accessToken, SseEmitter emitter, AtomicBoolean connected) {
        try {
            restClient.get()
                    .uri(monitoringBaseUrl + "/api/security-events/stream")
                    .header("Authorization", "Bearer " + accessToken)
                    .accept(MediaType.TEXT_EVENT_STREAM)
                    .exchange((request, response) -> {
                        if (!response.getStatusCode().is2xxSuccessful()) {
                            throw new IllegalStateException("Threat Monitoring Service returned HTTP "
                                    + response.getStatusCode().value());
                        }
                        try {
                            forwardSse(response, emitter, connected);
                        } catch (Exception e) {
                            throw new RuntimeException(e);
                        }
                        return null;
                    });
            if (connected.get()) {
                emitter.complete();
            }
        } catch (Exception ex) {
            if (connected.get()) {
                emitter.completeWithError(ex);
            }
        } finally {
            connected.set(false);
        }
    }

    private void forwardSse(ClientHttpResponse response, SseEmitter emitter, AtomicBoolean connected)
            throws Exception {
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(response.getBody(), StandardCharsets.UTF_8))) {
            String line;
            String id = null;
            String eventName = "message";
            StringBuilder data = new StringBuilder();

            while (connected.get() && (line = reader.readLine()) != null) {
                if (line.isEmpty()) {
                    if (!data.isEmpty()) {
                        String payload = data.substring(0, data.length() - 1);
                        SseEmitter.SseEventBuilder event = SseEmitter.event().data(payload);
                        if (id != null) event.id(id);
                        if (eventName != null && !eventName.isBlank()) event.name(eventName);
                        emitter.send(event);
                    }
                    id = null;
                    eventName = "message";
                    data.setLength(0);
                } else if (line.startsWith("data:")) {
                    data.append(line.substring(5).stripLeading()).append('\n');

                } else if (line.startsWith("id:")) {
                    id = line.substring(3).stripLeading();
                } else if (line.startsWith("event:")) {
                    eventName = line.substring(6).stripLeading();
                }
                // SSE comments are keep-alives; reading them also checks disconnect state.
            }
        }
    }
}
