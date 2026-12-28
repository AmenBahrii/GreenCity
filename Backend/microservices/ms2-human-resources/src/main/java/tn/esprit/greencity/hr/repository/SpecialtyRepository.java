package tn.esprit.greencity.hr.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.greencity.hr.entity.Specialty;

public interface SpecialtyRepository extends JpaRepository<Specialty, Long> {

    List<Specialty> findAllByOrderByName();

    boolean existsByNameIgnoreCase(String name);
}
