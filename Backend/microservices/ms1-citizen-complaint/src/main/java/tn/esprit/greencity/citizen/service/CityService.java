package tn.esprit.greencity.citizen.service;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.greencity.citizen.dto.CityRequest;
import tn.esprit.greencity.citizen.dto.CityResponse;
import tn.esprit.greencity.citizen.entity.City;
import tn.esprit.greencity.citizen.exception.ConflictException;
import tn.esprit.greencity.citizen.exception.ResourceNotFoundException;
import tn.esprit.greencity.citizen.repository.CityRepository;
import tn.esprit.greencity.citizen.security.CurrentUser;
import tn.esprit.greencity.citizen.security.CurrentUser.Role;

@Service
public class CityService {

    private final CityRepository cityRepository;
    private final CurrentUser currentUser;

    public CityService(CityRepository cityRepository, CurrentUser currentUser) {
        this.cityRepository = cityRepository;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public List<CityResponse> findAll(boolean includeInactive) {
        if (includeInactive) {
            currentUser.requireRole(Role.ADMIN);
            return cityRepository.findAll().stream()
                    .map(CityResponse::from)
                    .toList();
        }
        currentUser.requireIdentity();
        return cityRepository.findByIsActiveTrue().stream()
                .map(CityResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public CityResponse findById(Long id) {
        currentUser.requireIdentity();
        return CityResponse.from(getCityOrThrow(id));
    }

    @Transactional
    public CityResponse create(CityRequest request) {
        currentUser.requireRole(Role.ADMIN);

        String name = request.name().trim();
        String region = request.region().trim();
        String address = request.address().trim();
        String postalCode = request.postalCode().trim();

        if (cityRepository.existsByNameIgnoreCaseAndPostalCodeIgnoreCase(name, postalCode)) {
            throw new ConflictException(
                    "City already exists with name '" + name + "' and postal code '" + postalCode + "'"
            );
        }

        City city = new City(name, region, address, postalCode, true);
        return CityResponse.from(cityRepository.save(city));
    }

    @Transactional
    public CityResponse update(Long id, CityRequest request) {
        currentUser.requireRole(Role.ADMIN);

        City city = getCityOrThrow(id);
        currentUser.requireAdminOf(id);

        String name = request.name().trim();
        String region = request.region().trim();
        String address = request.address().trim();
        String postalCode = request.postalCode().trim();

        if (cityRepository.existsByNameIgnoreCaseAndPostalCodeIgnoreCaseAndIdNot(name, postalCode, id)) {
            throw new ConflictException(
                    "Another city already exists with name '" + name + "' and postal code '" + postalCode + "'"
            );
        }

        city.setName(name);
        city.setRegion(region);
        city.setAddress(address);
        city.setPostalCode(postalCode);

        return CityResponse.from(cityRepository.save(city));
    }

    @Transactional
    public void deactivate(Long id) {
        currentUser.requireRole(Role.ADMIN);

        City city = getCityOrThrow(id);
        currentUser.requireAdminOf(id);
        city.setActive(false);
        cityRepository.save(city);
    }

    private City getCityOrThrow(Long id) {
        return cityRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("City not found with id: " + id));
    }
}
