package tn.esprit.greencity.operations.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Stores an event in the same transaction as the change it announces, so neither exists without the other.
 * OutboxSender delivers it, as soon as RabbitMQ is reachable.
 */
@Component
public class Outbox {

    private final OutboxEventRepository repository;
    private final ObjectMapper objectMapper;

    public Outbox(OutboxEventRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void add(String routingKey, String eventType, Object payload) {
        DomainEvent event = new DomainEvent(
                UUID.randomUUID().toString(), eventType, Instant.now(), objectMapper.valueToTree(payload));
        try {
            repository.save(new OutboxEvent(routingKey, objectMapper.writeValueAsString(event)));
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Event cannot be written as JSON: " + eventType, ex);
        }
    }
}
