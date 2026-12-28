package tn.esprit.greencity.operations.messaging;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Instant;

/** What travels through RabbitMQ. The eventId lets a consumer ignore an event it already handled. */
public record DomainEvent(String eventId, String eventType, Instant occurredAt, JsonNode payload) {
}
