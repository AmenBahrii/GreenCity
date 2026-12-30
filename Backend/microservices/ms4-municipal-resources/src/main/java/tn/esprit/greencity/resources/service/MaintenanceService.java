package tn.esprit.greencity.resources.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.greencity.resources.dto.MaintenanceRequest;
import tn.esprit.greencity.resources.dto.MaintenanceResponse;
import tn.esprit.greencity.resources.dto.MaintenanceUpdateRequest;
import tn.esprit.greencity.resources.entity.MaintenanceStatus;
import tn.esprit.greencity.resources.entity.ResourceMaintenance;
import tn.esprit.greencity.resources.entity.ResourceStatus;
import tn.esprit.greencity.resources.entity.ResourceType;
import tn.esprit.greencity.resources.exception.ConflictException;
import tn.esprit.greencity.resources.exception.ResourceNotFoundException;
import tn.esprit.greencity.resources.repository.EquipmentRepository;
import tn.esprit.greencity.resources.repository.MaintenanceRepository;
import tn.esprit.greencity.resources.repository.ReservationRepository;
import tn.esprit.greencity.resources.repository.VehicleRepository;
import tn.esprit.greencity.resources.security.CurrentUser;
import tn.esprit.greencity.resources.security.CurrentUser.Role;

@Service
public class MaintenanceService {

    private static final Map<MaintenanceStatus, Set<MaintenanceStatus>> NEXT = Map.of(
            MaintenanceStatus.PLANNED, Set.of(MaintenanceStatus.IN_PROGRESS, MaintenanceStatus.CANCELLED),
            MaintenanceStatus.IN_PROGRESS, Set.of(MaintenanceStatus.COMPLETED, MaintenanceStatus.CANCELLED));

    private final MaintenanceRepository maintenances;
    private final VehicleRepository vehicles;
    private final EquipmentRepository equipment;
    private final ReservationRepository reservations;
    private final CurrentUser currentUser;

    public MaintenanceService(
            MaintenanceRepository maintenances,
            VehicleRepository vehicles,
            EquipmentRepository equipment,
            ReservationRepository reservations,
            CurrentUser currentUser) {
        this.maintenances = maintenances;
        this.vehicles = vehicles;
        this.equipment = equipment;
        this.reservations = reservations;
        this.currentUser = currentUser;
    }

    /** The vehicle or equipment behind a maintenance, whichever it is. */
    private record Target(Long cityId, String label, ResourceStatus status, Consumer<ResourceStatus> changeStatus) {
    }

    @Transactional
    public List<MaintenanceResponse> findAll() {
        Long cityId = currentUser.requireRole(Role.ADMIN).requireCity();
        return maintenances.findByCity(cityId).stream()
                .map(m -> MaintenanceResponse.from(m, target(m.getResourceType(), m.getResourceId()).label()))
                .toList();
    }

    @Transactional
    public MaintenanceResponse plan(MaintenanceRequest request) {
        currentUser.requireRole(Role.ADMIN);
        Target target = target(request.resourceType(), request.resourceId());
        currentUser.requireAdminOf(target.cityId());
        return MaintenanceResponse.from(maintenances.save(new ResourceMaintenance(request.resourceType(),
                request.resourceId(), request.description().trim(), request.maintenanceDate())), target.label());
    }

    /** Starting it takes the resource out of use; finishing or cancelling it puts the resource back. */
    @Transactional
    public MaintenanceResponse update(Long id, MaintenanceUpdateRequest request) {
        currentUser.requireRole(Role.ADMIN);
        ResourceMaintenance maintenance = maintenances.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Maintenance not found with id: " + id));
        Target target = target(maintenance.getResourceType(), maintenance.getResourceId());
        currentUser.requireAdminOf(target.cityId());
        if (!NEXT.getOrDefault(maintenance.getStatus(), Set.of()).contains(request.status())) {
            throw new ConflictException("A maintenance cannot go from " + maintenance.getStatus() + " to " + request.status());
        }
        if (request.status() == MaintenanceStatus.IN_PROGRESS) {
            start(maintenance, target);
        } else if (maintenance.getStatus() == MaintenanceStatus.IN_PROGRESS
                && target.status() == ResourceStatus.MAINTENANCE) {
            target.changeStatus().accept(ResourceStatus.AVAILABLE);
        }
        maintenance.changeStatus(request.status(), request.cost());
        return MaintenanceResponse.from(maintenance, target.label());
    }

    private void start(ResourceMaintenance maintenance, Target target) {
        LocalDateTime now = LocalDateTime.now();
        if (target.status() == ResourceStatus.MAINTENANCE) {
            throw new ConflictException(target.label() + " is already in maintenance");
        }
        if (reservations.countReserved(maintenance.getResourceType(), maintenance.getResourceId(), now, now.plusMinutes(1)) > 0) {
            throw new ConflictException(target.label() + " is reserved by a task at the moment");
        }
        target.changeStatus().accept(ResourceStatus.MAINTENANCE);
    }

    /** Locked, so nobody reserves it at the same moment. */
    private Target target(ResourceType type, Long id) {
        return type == ResourceType.VEHICLE
                ? vehicles.findAndLock(id)
                        .map(v -> new Target(v.getCityId(), v.getRegistrationNumber(), v.getStatus(), v::setStatus))
                        .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found with id: " + id))
                : equipment.findAndLock(id)
                        .map(e -> new Target(e.getCityId(), e.getName(), e.getCondition(), e::setCondition))
                        .orElseThrow(() -> new ResourceNotFoundException("Equipment not found with id: " + id));
    }
}
