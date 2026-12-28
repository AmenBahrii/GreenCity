package tn.esprit.greencity.hr.service;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.greencity.hr.dto.SpecialtyRequest;
import tn.esprit.greencity.hr.dto.SpecialtyResponse;
import tn.esprit.greencity.hr.entity.Specialty;
import tn.esprit.greencity.hr.exception.ConflictException;
import tn.esprit.greencity.hr.repository.SpecialtyRepository;
import tn.esprit.greencity.hr.security.CurrentUser;
import tn.esprit.greencity.hr.security.CurrentUser.Role;

@Service
public class SpecialtyService {

    private final SpecialtyRepository specialties;
    private final CurrentUser currentUser;

    public SpecialtyService(SpecialtyRepository specialties, CurrentUser currentUser) {
        this.specialties = specialties;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public List<SpecialtyResponse> findAll() {
        currentUser.requireRole(Role.ADMIN, Role.EMPLOYEE);
        return specialties.findAllByOrderByName().stream().map(SpecialtyResponse::from).toList();
    }

    @Transactional
    public SpecialtyResponse create(SpecialtyRequest request) {
        currentUser.requireRole(Role.ADMIN);
        String name = request.name().trim();
        if (specialties.existsByNameIgnoreCase(name)) {
            throw new ConflictException("The specialty " + name + " already exists");
        }
        return SpecialtyResponse.from(specialties.save(new Specialty(name, request.description())));
    }
}
