package tn.esprit.greencity.resources.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.greencity.resources.entity.StockMovement;

public interface StockMovementRepository extends JpaRepository<StockMovement, Long> {

    List<StockMovement> findTop50ByStockItemIdOrderByIdDesc(Long stockItemId);
}
