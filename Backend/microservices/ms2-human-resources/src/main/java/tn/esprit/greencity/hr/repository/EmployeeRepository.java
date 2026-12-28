package tn.esprit.greencity.hr.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.greencity.hr.entity.Employee;
import tn.esprit.greencity.hr.entity.EmploymentStatus;

public interface EmployeeRepository extends JpaRepository<Employee, Long> {

    List<Employee> findByCityIdOrderByLastNameAscFirstNameAsc(Long cityId);

    List<Employee> findByCityIdAndEmploymentStatus(Long cityId, EmploymentStatus status);

    Optional<Employee> findByKeycloakUserId(String keycloakUserId);

    Optional<Employee> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);
}
