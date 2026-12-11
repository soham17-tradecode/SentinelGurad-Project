package com.sentinelGuard.threat_monitoring_service.controller;

import com.sentinelGuard.threat_monitoring_service.entity.securityEventEntity;
import com.sentinelGuard.threat_monitoring_service.service.securityEventStreamService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/security-events")
public class securityEventStreamController {
    private final securityEventStreamService streamService;
    private static final ScheduledExecutorService EXECUTOR = Executors.newScheduledThreadPool(2, r -> {
        Thread thread = new Thread(r, "security-event-sse");
        thread.setDaemon(true);
        return thread;
    });

    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream() {
        SseEmitter emitter = new SseEmitter(0L);
        AtomicLong lastId = new AtomicLong(0L);

        try {
            List<securityEventEntity> initial = streamService.latest();
            if (!initial.isEmpty()) {
                for (int i = initial.size() - 1; i >= 0; i--) {
                    securityEventEntity event = initial.get(i);
                    emitter.send(SseEmitter.event().id(String.valueOf(event.getId())).name("security-event").data(event));
                }
                lastId.set(initial.get(0).getId());
            }
        } catch (Exception ex) {
            emitter.completeWithError(ex);
            return emitter;
        }

        final Runnable[] pollTask = new Runnable[1];
        pollTask[0] = () -> {
            try {
                List<securityEventEntity> fresh = streamService.after(lastId.get());
                for (securityEventEntity event : fresh) {
                    emitter.send(SseEmitter.event().id(String.valueOf(event.getId())).name("security-event").data(event));
                    lastId.set(event.getId());
                }
                emitter.send(SseEmitter.event().comment("keep-alive"));
            } catch (IOException | IllegalStateException ex) {
                emitter.complete();
            } catch (Exception ex) {
                emitter.completeWithError(ex);
            }
        };
        var future = EXECUTOR.scheduleAtFixedRate(pollTask[0], 2, 2, TimeUnit.SECONDS);
        emitter.onCompletion(() -> future.cancel(true));
        emitter.onTimeout(() -> future.cancel(true));
        emitter.onError(error -> future.cancel(true));
        return emitter;
    }
}
