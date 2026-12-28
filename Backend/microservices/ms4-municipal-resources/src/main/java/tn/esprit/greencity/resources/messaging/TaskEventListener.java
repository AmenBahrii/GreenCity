package tn.esprit.greencity.resources.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.greencity.resources.service.ReservationService;

@Component
public class TaskEventListener {

    private final ObjectMapper objectMapper;
    private final ProcessedEventRepository processedEvents;
    private final ReservationService reservationService;

    public TaskEventListener(
            ObjectMapper objectMapper,
            ProcessedEventRepository processedEvents,
            ReservationService reservationService) {
        this.objectMapper = objectMapper;
        this.processedEvents = processedEvents;
        this.reservationService = reservationService;
    }

    @RabbitListener(queues = RabbitConfig.QUEUE)
    @Transactional
    public void receive(Message message) throws IOException {
        DomainEvent event = objectMapper.readValue(message.getBody(), DomainEvent.class);
        if (processedEvents.existsById(event.eventId())) {
            return;
        }
        if (event.eventType().equals("TaskCompleted")) {
            reservationService.releaseTask(event.payload().required("taskId").asLong());
        }
        processedEvents.save(new ProcessedEvent(event.eventId()));
    }
}
