package tn.esprit.greencity.operations.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** MS2. */
@FeignClient(name = "ms2-human-resources", fallbackFactory = HrClientFallback.class)
public interface HrClient {

    record EmployeeDto(Long id, String firstName, String lastName, Long cityId, String employmentStatus) {
    }

    @GetMapping("/api/v1/employees/{id}")
    EmployeeDto getEmployee(@PathVariable("id") Long id);

    @GetMapping("/api/v1/employees/me")
    EmployeeDto getMe();
}
