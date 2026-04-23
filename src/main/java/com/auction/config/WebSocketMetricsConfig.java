package com.auction.config;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Tracks active WebSocket sessions and exposes the count as a Micrometer Gauge
 * so it appears in /actuator/metrics/websocket.sessions.active.
 */
@Configuration
public class WebSocketMetricsConfig {

    private final AtomicInteger activeSessions = new AtomicInteger(0);

    public WebSocketMetricsConfig(MeterRegistry registry) {
        Gauge.builder("websocket.sessions.active", activeSessions, AtomicInteger::get)
             .description("Number of currently active WebSocket sessions")
             .register(registry);
    }

    @EventListener
    public void onConnect(SessionConnectedEvent event) {
        activeSessions.incrementAndGet();
    }

    @EventListener
    public void onDisconnect(SessionDisconnectEvent event) {
        activeSessions.decrementAndGet();
    }
}
