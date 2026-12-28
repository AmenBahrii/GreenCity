package tn.esprit.greencity.citizen.messaging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.greencity.citizen.entity.ComplaintStatus;
import tn.esprit.greencity.citizen.service.ComplaintService;

/** Lets the citizen follow the work done in MS3. */
@Component
public class TaskEventListener {

    private final ObjectMapper objectMapper;
    private final ProcessedEventRepository processedEvents;
    private final ComplaintService complaintService;

    public TaskEventListener(
            ObjectMapper objectMapper,
            ProcessedEventRepository processedEvents,
            ComplaintService complaintService) {
        this.objectMapper = objectMapper;
        this.processedEvents = processedEvents;
        this.complaintService = complaintService;
    }

    @RabbitListener(queues = RabbitConfig.QUEUE)
    @Transactional
    public void receive(Message message) throws IOException {
        DomainEvent event = objectMapper.readValue(message.getBody(), DomainEvent.class);
        if (processedEvents.existsById(event.eventId())) {
            return;
        }
        switch (event.eventType()) {
            case "TaskAssigned" -> advance(event.payload(), ComplaintStatus.ASSIGNED, "An employee was assigned");
            case "TaskStarted" -> advance(event.payload(), ComplaintStatus.IN_PROGRESS, "The work has started");
            case "TaskCompleted" -> advance(event.payload(), ComplaintStatus.RESOLVED, "The work is done and verified");
            default -> {
                // Not for this service
            }
        }
        processedEvents.save(new ProcessedEvent(event.eventId()));
    }

    private void advance(JsonNode task, ComplaintStatus status, String comment) {
        complaintService.advance(
                task.required("complaintId").asLong(), status, task.required("changedBy").asText(), comment);
    }
}
