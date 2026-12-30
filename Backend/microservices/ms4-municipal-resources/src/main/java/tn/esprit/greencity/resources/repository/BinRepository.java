package tn.esprit.greencity.resources.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import tn.esprit.greencity.resources.entity.Bin;

public interface BinRepository extends JpaRepository<Bin, Long> {

    List<Bin> findByCityIdOrderByFillLevelDescReferenceAsc(Long cityId);

    boolean existsByReferenceIgnoreCase(String reference);

    /** Of the bins in use. */
    @Query("""
            select coalesce(avg(b.fillLevel), 0) from Bin b where b.cityId = :cityId
              and b.condition <> tn.esprit.greencity.resources.entity.BinCondition.OUT_OF_SERVICE""")
    double averageFill(Long cityId);
}
