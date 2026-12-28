package tn.esprit.greencity.operations.messaging;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** An event waiting to be sent, or already sent, to RabbitMQ. */
@Entity
@Table(name = "outbox_events")
public class OutboxEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "routing_key", nullable = false, length = 60)
    private String routingKey;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String body;

    @Column(name = "sent_at")
    private Instant sentAt;

    protected OutboxEvent() {
    }

    public OutboxEvent(String routingKey, String body) {
        this.routingKey = routingKey;
        this.body = body;
    }

    public String getRoutingKey() {
        return routingKey;
    }

    public String getBody() {
        return body;
    }

    public void markSent() {
        this.sentAt = Instant.now();
    }
}
