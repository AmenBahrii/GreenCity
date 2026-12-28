package tn.esprit.greencity.resources.repository;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import tn.esprit.greencity.resources.entity.ReservationStatus;
import tn.esprit.greencity.resources.entity.ResourceReservation;
import tn.esprit.greencity.resources.entity.ResourceType;

public interface ReservationRepository extends JpaRepository<ResourceReservation, Long> {

    List<ResourceReservation> findByTaskIdAndStatus(Long taskId, ReservationStatus status);

    /** How many are already taken at some point of the period. */
    @Query("""
            select coalesce(sum(r.quantity), 0) from ResourceReservation r
            where r.resourceType = :type and r.resourceId = :resourceId
              and r.status = tn.esprit.greencity.resources.entity.ReservationStatus.CONFIRMED
              and r.startDate < :end and r.endDate > :start""")
    long countReserved(ResourceType type, Long resourceId, LocalDateTime start, LocalDateTime end);
}
