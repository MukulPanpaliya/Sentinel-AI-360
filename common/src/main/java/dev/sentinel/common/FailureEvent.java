package dev.sentinel.common;
import java.time.Instant;
import java.util.UUID;
public record FailureEvent(UUID eventId, String service, String type, String correlationId, String message, Instant occurredAt) {
    public static FailureEvent of(String service, String type, String correlationId, String message) {
        return new FailureEvent(UUID.randomUUID(), service, type, correlationId, message, Instant.now());
    }
}
