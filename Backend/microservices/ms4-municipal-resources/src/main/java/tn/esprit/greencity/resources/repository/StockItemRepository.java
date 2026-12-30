package tn.esprit.greencity.resources.repository;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import tn.esprit.greencity.resources.entity.StockItem;

public interface StockItemRepository extends JpaRepository<StockItem, Long> {

    List<StockItem> findByCityIdOrderByName(Long cityId);

    boolean existsByCityIdAndNameIgnoreCase(Long cityId, String name);

    /** Two movements of the same item wait for each other. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from StockItem s where s.id = :id")
    Optional<StockItem> findAndLock(Long id);
}
