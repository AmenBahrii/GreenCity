package tn.esprit.greencity.resources.repository;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import tn.esprit.greencity.resources.entity.Vehicle;

public interface VehicleRepository extends JpaRepository<Vehicle, Long> {

    List<Vehicle> findByCityIdOrderByRegistrationNumber(Long cityId);

    boolean existsByRegistrationNumberIgnoreCase(String registrationNumber);

    /** Two reservations of the same vehicle wait for each other. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from Vehicle v where v.id = :id")
    Optional<Vehicle> findAndLock(Long id);
}
