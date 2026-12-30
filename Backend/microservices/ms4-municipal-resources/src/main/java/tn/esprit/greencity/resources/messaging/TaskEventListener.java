package tn.esprit.greencity.resources.messaging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.greencity.resources.service.IndicatorService;
import tn.esprit.greencity.resources.service.ReservationService;

@Component
public class TaskEventListener {

    private final ObjectMapper objectMapper;
    private final ProcessedEventRepository processedEvents;
    private final ReservationService reservationService;
    private final IndicatorService indicatorService;

    public TaskEventListener(
            ObjectMapper objectMapper,
            ProcessedEventRepository processedEvents,
            ReservationService reservationService,
            IndicatorService indicatorService) {
        this.objectMapper = objectMapper;
        this.processedEvents = processedEvents;
        this.reservationService = reservationService;
        this.indicatorService = indicatorService;
    }

    @RabbitListener(queues = RabbitConfig.QUEUE)
    @Transactional
    public void receive(Message message) throws IOException {
        DomainEvent event = objectMapper.readValue(message.getBody(), DomainEvent.class);
        if (processedEvents.existsById(event.eventId())) {
            return;
        }
        JsonNode task = event.payload();
        boolean completed = event.eventType().equals("TaskCompleted");
        if (completed || event.eventType().equals("TaskCancelled")) {
            reservationService.releaseTask(task.required("taskId").asLong());
        }
        if (completed && task.path("cityId").isNumber()) {
            indicatorService.recordCompletedTask(
                    task.get("cityId").asLong(), task.path("onTime").asBoolean(), wasteKg(task.path("operations")));
        }
        processedEvents.save(new ProcessedEvent(event.eventId()));
    }

    /** Only waste weighed in kilograms can be added up; other units stay in MS3's records. */
    private static double wasteKg(JsonNode operations) {
        double total = 0;
        for (JsonNode operation : operations) {
            if (operation.path("operationType").asText().equals("WASTE_COLLECTION")
                    && operation.path("unit").asText().equalsIgnoreCase("kg")) {
                total += operation.path("quantity").asDouble();
            }
        }
        return total;
    }
}
