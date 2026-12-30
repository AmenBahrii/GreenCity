package tn.esprit.greencity.resources.service;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.greencity.resources.dto.EquipmentRequest;
import tn.esprit.greencity.resources.dto.EquipmentResponse;
import tn.esprit.greencity.resources.dto.VehicleRequest;
import tn.esprit.greencity.resources.dto.VehicleResponse;
import tn.esprit.greencity.resources.entity.Equipment;
import tn.esprit.greencity.resources.entity.ResourceStatus;
import tn.esprit.greencity.resources.entity.ResourceType;
import tn.esprit.greencity.resources.entity.Vehicle;
import tn.esprit.greencity.resources.exception.ConflictException;
import tn.esprit.greencity.resources.exception.ResourceNotFoundException;
import tn.esprit.greencity.resources.repository.EquipmentRepository;
import tn.esprit.greencity.resources.repository.ReservationRepository;
import tn.esprit.greencity.resources.repository.VehicleRepository;
import tn.esprit.greencity.resources.security.CurrentUser;
import tn.esprit.greencity.resources.security.CurrentUser.Role;

/** Vehicles and equipment of the administrator's city. */
@Service
public class FleetService {

    private final VehicleRepository vehicles;
    private final EquipmentRepository equipment;
    private final ReservationRepository reservations;
    private final CurrentUser currentUser;

    public FleetService(
            VehicleRepository vehicles,
            EquipmentRepository equipment,
            ReservationRepository reservations,
            CurrentUser currentUser) {
        this.vehicles = vehicles;
        this.equipment = equipment;
        this.reservations = reservations;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public List<VehicleResponse> findVehicles(LocalDateTime from, LocalDateTime to) {
        return vehicles.findByCityIdOrderByRegistrationNumber(myCity()).stream()
                .map(vehicle -> VehicleResponse.from(vehicle, from == null || to == null ? null
                        : vehicle.getStatus() == ResourceStatus.AVAILABLE
                                && reservations.countReserved(ResourceType.VEHICLE, vehicle.getId(), from, to) == 0))
                .toList();
    }

    @Transactional
    public VehicleResponse createVehicle(VehicleRequest request) {
        Long cityId = myCity();
        String number = request.registrationNumber().trim();
        if (vehicles.existsByRegistrationNumberIgnoreCase(number)) {
            throw new ConflictException("A vehicle already has the registration number " + number);
        }
        return VehicleResponse.from(vehicles.save(new Vehicle(number, request.type(), request.brand().trim(),
                request.model().trim(), request.capacity(), cityId)), null);
    }

    @Transactional
    public VehicleResponse changeVehicleStatus(Long id, ResourceStatus status) {
        currentUser.requireRole(Role.ADMIN);
        Vehicle vehicle = vehicles.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found with id: " + id));
        currentUser.requireAdminOf(vehicle.getCityId());
        vehicle.setStatus(status);
        return VehicleResponse.from(vehicle, null);
    }

    @Transactional(readOnly = true)
    public List<EquipmentResponse> findEquipment(LocalDateTime from, LocalDateTime to) {
        return equipment.findByCityIdOrderByName(myCity()).stream()
                .map(item -> EquipmentResponse.from(item, from == null || to == null ? null
                        : item.getCondition() != ResourceStatus.AVAILABLE ? 0L
                                : Math.max(0, item.getQuantity()
                                        - reservations.countReserved(ResourceType.EQUIPMENT, item.getId(), from, to))))
                .toList();
    }

    @Transactional
    public EquipmentResponse createEquipment(EquipmentRequest request) {
        return EquipmentResponse.from(equipment.save(new Equipment(request.name().trim(),
                request.category().trim(), request.quantity(), myCity())), null);
    }

    @Transactional
    public EquipmentResponse changeEquipmentStatus(Long id, ResourceStatus status) {
        currentUser.requireRole(Role.ADMIN);
        Equipment item = equipment.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Equipment not found with id: " + id));
        currentUser.requireAdminOf(item.getCityId());
        item.setCondition(status);
        return EquipmentResponse.from(item, null);
    }

    private Long myCity() {
        return currentUser.requireRole(Role.ADMIN).requireCity();
    }
}
