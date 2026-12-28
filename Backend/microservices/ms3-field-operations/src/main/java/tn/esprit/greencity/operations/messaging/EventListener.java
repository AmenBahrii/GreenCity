package tn.esprit.greencity.operations.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.List;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.greencity.operations.entity.Priority;
import tn.esprit.greencity.operations.entity.TaskResource;
import tn.esprit.greencity.operations.service.TaskService;

@Component
public class EventListener {

    private record ComplaintValidated(Long complaintId, Long cityId, String title, String description,
            String category, Priority priority, Double latitude, Double longitude, String validatedBy) {
    }

    private record ResourceReserved(Long taskId, List<TaskResource> resources) {
    }

    private final ObjectMapper objectMapper;
    private final ProcessedEventRepository processedEvents;
    private final TaskService taskService;

    public EventListener(ObjectMapper objectMapper, ProcessedEventRepository processedEvents, TaskService taskService) {
        this.objectMapper = objectMapper;
        this.processedEvents = processedEvents;
        this.taskService = taskService;
    }

    @RabbitListener(queues = RabbitConfig.QUEUE)
    @Transactional
    public void receive(Message message) throws IOException {
        DomainEvent event = objectMapper.readValue(message.getBody(), DomainEvent.class);
        if (processedEvents.existsById(event.eventId())) {
            return;
        }
        switch (event.eventType()) {
            case "ComplaintValidated" -> {
                ComplaintValidated complaint = objectMapper.treeToValue(event.payload(), ComplaintValidated.class);
                taskService.createFromComplaint(complaint.complaintId(), complaint.cityId(), complaint.title(),
                        complaint.description(), complaint.category(), complaint.priority(),
                        complaint.latitude(), complaint.longitude(), complaint.validatedBy());
            }
            case "ResourceReserved" -> {
                ResourceReserved reserved = objectMapper.treeToValue(event.payload(), ResourceReserved.class);
                taskService.confirmResources(reserved.taskId(), reserved.resources());
            }
            default -> {
                // Not for this service
            }
        }
        processedEvents.save(new ProcessedEvent(event.eventId()));
    }
}
