package tn.esprit.greencity.citizen.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.greencity.citizen.entity.CitizenProfile;

public interface CitizenProfileRepository extends JpaRepository<CitizenProfile, Long> {

    Optional<CitizenProfile> findByKeycloakUserId(String keycloakUserId);
}
