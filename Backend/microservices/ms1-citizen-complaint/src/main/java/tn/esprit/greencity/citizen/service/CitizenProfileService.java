package tn.esprit.greencity.citizen.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.greencity.citizen.dto.CitizenProfileRequest;
import tn.esprit.greencity.citizen.dto.CitizenProfileResponse;
import tn.esprit.greencity.citizen.entity.CitizenProfile;
import tn.esprit.greencity.citizen.entity.City;
import tn.esprit.greencity.citizen.exception.ConflictException;
import tn.esprit.greencity.citizen.exception.ResourceNotFoundException;
import tn.esprit.greencity.citizen.repository.CitizenProfileRepository;
import tn.esprit.greencity.citizen.repository.CityRepository;
import tn.esprit.greencity.citizen.security.CurrentUser;
import tn.esprit.greencity.citizen.security.CurrentUser.Role;

@Service
public class CitizenProfileService {

    private final CitizenProfileRepository citizenProfileRepository;
    private final CityRepository cityRepository;
    private final CurrentUser currentUser;

    public CitizenProfileService(
            CitizenProfileRepository citizenProfileRepository,
            CityRepository cityRepository,
            CurrentUser currentUser) {
        this.citizenProfileRepository = citizenProfileRepository;
        this.cityRepository = cityRepository;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public CitizenProfileResponse getMyProfile() {
        String userId = currentUser.requireRole(Role.CITIZEN).userId();
        CitizenProfile profile = citizenProfileRepository.findByKeycloakUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Citizen profile not found for current user"));
        return CitizenProfileResponse.from(profile);
    }

    @Transactional
    public CitizenProfileResponse upsertMyProfile(CitizenProfileRequest request) {
        String userId = currentUser.requireRole(Role.CITIZEN).userId();

        City city = cityRepository.findById(request.cityId())
                .orElseThrow(() -> new ResourceNotFoundException("City not found with id: " + request.cityId()));

        if (!city.isActive()) {
            throw new ConflictException("Cannot select an inactive city: " + city.getName());
        }

        CitizenProfile profile = citizenProfileRepository.findByKeycloakUserId(userId)
                .orElseGet(() -> new CitizenProfile(userId, city));
        profile.setCity(city);

        return CitizenProfileResponse.from(citizenProfileRepository.save(profile));
    }
}
