package tn.esprit.greencity.operations.client;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import tn.esprit.greencity.operations.entity.TaskResource;

/** MS4. */
@FeignClient(name = "ms4-municipal-resources", fallbackFactory = ResourcesClientFallback.class)
public interface ResourcesClient {

    record ReservationDto(Long taskId, LocalDateTime startDate, LocalDateTime endDate, List<TaskResource> resources) {
    }

    /** Reserves all the resources or none; repeating the call for the same task is safe. */
    @PostMapping("/api/v1/reservations")
    void reserve(@RequestBody ReservationDto reservation);
}
