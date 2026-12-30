package tn.esprit.greencity.citizen.messaging;

import java.util.ArrayList;
import java.util.List;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarable;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** This service's queue. A message that fails three times moves to the ".dlq" queue instead of being lost. */
@Configuration
@EnableScheduling
public class RabbitConfig {

    public static final String EXCHANGE = "greencity.events";
    public static final String QUEUE = "ms1.events";

    private static final String DEAD_LETTER_EXCHANGE = "greencity.events.dlx";
    private static final List<String> ROUTING_KEYS = List.of("task.assigned", "task.started", "task.completed", "task.cancelled");

    @Bean
    Declarables topology() {
        TopicExchange exchange = new TopicExchange(EXCHANGE);
        DirectExchange deadLetterExchange = new DirectExchange(DEAD_LETTER_EXCHANGE);
        Queue queue = QueueBuilder.durable(QUEUE)
                .deadLetterExchange(DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(QUEUE)
                .build();
        Queue deadLetterQueue = QueueBuilder.durable(QUEUE + ".dlq").build();

        List<Declarable> all = new ArrayList<>(List.of(exchange, deadLetterExchange, queue, deadLetterQueue,
                BindingBuilder.bind(deadLetterQueue).to(deadLetterExchange).with(QUEUE)));
        ROUTING_KEYS.forEach(key -> all.add(BindingBuilder.bind(queue).to(exchange).with(key)));
        return new Declarables(all);
    }
}
