package tn.esprit.greencity.citizen.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.greencity.citizen.entity.City;

public interface CityRepository extends JpaRepository<City, Long> {

    List<City> findByIsActiveTrue();

    boolean existsByNameIgnoreCaseAndPostalCodeIgnoreCase(String name, String postalCode);

    boolean existsByNameIgnoreCaseAndPostalCodeIgnoreCaseAndIdNot(String name, String postalCode, Long id);
}
