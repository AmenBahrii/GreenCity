package tn.esprit.greencity.resources.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.greencity.resources.entity.EnvironmentalIndicator;
import tn.esprit.greencity.resources.entity.IndicatorType;

public interface IndicatorRepository extends JpaRepository<EnvironmentalIndicator, Long> {

    Optional<EnvironmentalIndicator> findByCityIdAndIndicatorTypeAndPeriod(Long cityId, IndicatorType type, String period);

    List<EnvironmentalIndicator> findByCityIdOrderByPeriodDescIndicatorTypeAsc(Long cityId);
}
