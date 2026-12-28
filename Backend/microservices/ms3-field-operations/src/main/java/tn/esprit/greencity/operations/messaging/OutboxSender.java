package tn.esprit.greencity.operations.messaging;

import java.nio.charset.StandardCharsets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Sends the waiting events in order. An event counts as sent only once RabbitMQ has confirmed it. */
@Component
@ConditionalOnProperty(name = "greencity.outbox.enabled", matchIfMissing = true)
public class OutboxSender {

    private static final Logger log = LoggerFactory.getLogger(OutboxSender.class);
    private static final long CONFIRM_TIMEOUT_MS = 5_000;

    private final OutboxEventRepository repository;
    private final RabbitTemplate rabbitTemplate;

    public OutboxSender(OutboxEventRepository repository, RabbitTemplate rabbitTemplate) {
        this.repository = repository;
        this.rabbitTemplate = rabbitTemplate;
    }

    @Scheduled(fixedDelay = 500)
    public void sendWaitingEvents() {
        for (OutboxEvent event : repository.findTop50BySentAtIsNullOrderById()) {
            try {
                send(event);
            } catch (AmqpException ex) {
                log.warn("RabbitMQ is unreachable, events stay in the outbox: {}", ex.getMessage());
                return;
            }
            event.markSent();
            repository.save(event);
        }
    }

    private void send(OutboxEvent event) {
        Message message = MessageBuilder.withBody(event.getBody().getBytes(StandardCharsets.UTF_8))
                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                .build();
        rabbitTemplate.invoke(channel -> {
            channel.send(RabbitConfig.EXCHANGE, event.getRoutingKey(), message);
            channel.waitForConfirmsOrDie(CONFIRM_TIMEOUT_MS);
            return null;
        });
    }
}
