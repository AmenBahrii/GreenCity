package tn.esprit.greencity.resources.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** MS3. */
@FeignClient(name = "ms3-field-operations", fallbackFactory = TaskClientFallback.class)
public interface TaskClient {

    record TaskDto(Long id, Long cityId, String status) {
    }

    /** MS3 refuses a task that is not the caller's: an employee's own, or one of the administrator's city. */
    @GetMapping("/api/v1/tasks/{id}")
    TaskDto getTask(@PathVariable("id") Long id);
}
