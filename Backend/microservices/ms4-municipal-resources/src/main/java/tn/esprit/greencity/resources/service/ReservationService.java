package tn.esprit.greencity.resources.service;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.greencity.resources.dto.ReservationRequest;
import tn.esprit.greencity.resources.dto.ReservationResponse;
import tn.esprit.greencity.resources.entity.Equipment;
import tn.esprit.greencity.resources.entity.ReservationStatus;
import tn.esprit.greencity.resources.entity.ResourceReservation;
import tn.esprit.greencity.resources.entity.ResourceStatus;
import tn.esprit.greencity.resources.entity.ResourceType;
import tn.esprit.greencity.resources.entity.Vehicle;
import tn.esprit.greencity.resources.exception.BadRequestException;
import tn.esprit.greencity.resources.exception.ConflictException;
import tn.esprit.greencity.resources.exception.ResourceNotFoundException;
import tn.esprit.greencity.resources.messaging.Outbox;
import tn.esprit.greencity.resources.repository.EquipmentRepository;
import tn.esprit.greencity.resources.repository.ReservationRepository;
import tn.esprit.greencity.resources.repository.VehicleRepository;
import tn.esprit.greencity.resources.security.CurrentUser;
import tn.esprit.greencity.resources.security.CurrentUser.Role;

@Service
public class ReservationService {

    private final ReservationRepository reservations;
    private final VehicleRepository vehicles;
    private final EquipmentRepository equipment;
    private final TaskAccess taskAccess;
    private final Outbox outbox;
    private final CurrentUser currentUser;

    public ReservationService(
            ReservationRepository reservations,
            VehicleRepository vehicles,
            EquipmentRepository equipment,
            TaskAccess taskAccess,
            Outbox outbox,
            CurrentUser currentUser) {
        this.reservations = reservations;
        this.vehicles = vehicles;
        this.equipment = equipment;
        this.taskAccess = taskAccess;
        this.outbox = outbox;
        this.currentUser = currentUser;
    }

    public List<ReservationResponse> findByTask(Long taskId) {
        Long cityId = taskAccess.requireCity(taskId);
        return reservations.findByTaskIdAndStatus(taskId, ReservationStatus.CONFIRMED).stream()
                .filter(reservation -> cityId.equals(cityOf(reservation)))
                .map(reservation -> ReservationResponse.from(reservation, labelOf(reservation)))
                .toList();
    }

    /**
     * Makes these the task's reservations, all or none. Whatever the task held before is given back first,
     * so MS3 can safely repeat a call whose answer it never received, or change its mind.
     */
    @Transactional
    public List<ReservationResponse> reserve(ReservationRequest request) {
        currentUser.requireRole(Role.ADMIN);
        if (!request.endDate().isAfter(request.startDate())) {
            throw new BadRequestException("The end of the reservation must be after its start");
        }
        List<ResourceReservation> previous =
                reservations.findByTaskIdAndStatus(request.taskId(), ReservationStatus.CONFIRMED);
        previous.forEach(reservation -> currentUser.requireAdminOf(cityOf(reservation)));
        previous.forEach(reservation -> reservation.close(ReservationStatus.CANCELLED));
        reservations.flush();

        // Always locked in the same order, so two requests cannot block each other
        List<ReservationResponse> confirmed = request.resources().stream()
                .sorted(Comparator.comparing(ReservationRequest.Item::resourceType)
                        .thenComparing(ReservationRequest.Item::resourceId))
                .map(item -> reserve(request, item))
                .toList();
        outbox.add("resource.reserved", "ResourceReserved",
                Map.of("taskId", request.taskId(), "resources", request.resources()));
        return confirmed;
    }

    @Transactional
    public void cancel(Long id) {
        currentUser.requireRole(Role.ADMIN);
        ResourceReservation reservation = reservations.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Reservation not found with id: " + id));
        currentUser.requireAdminOf(cityOf(reservation));
        reservation.close(ReservationStatus.CANCELLED);
    }

    /** Called when MS3 announces that the task is completed or cancelled. */
    @Transactional
    public void releaseTask(Long taskId) {
        reservations.findByTaskIdAndStatus(taskId, ReservationStatus.CONFIRMED)
                .forEach(reservation -> reservation.close(ReservationStatus.RELEASED));
    }

    private ReservationResponse reserve(ReservationRequest request, ReservationRequest.Item item) {
        if (item.resourceType() == ResourceType.VEHICLE) {
            Vehicle vehicle = vehicles.findAndLock(item.resourceId())
                    .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found with id: " + item.resourceId()));
            check(request, item, vehicle.getCityId(), vehicle.getStatus(), 1, vehicle.getRegistrationNumber());
        } else {
            Equipment tool = equipment.findAndLock(item.resourceId())
                    .orElseThrow(() -> new ResourceNotFoundException("Equipment not found with id: " + item.resourceId()));
            check(request, item, tool.getCityId(), tool.getCondition(), tool.getQuantity(), tool.getName());
        }
        ResourceReservation reservation = reservations.saveAndFlush(new ResourceReservation(request.taskId(),
                item.resourceType(), item.resourceId(), item.quantity(), request.startDate(), request.endDate()));
        return ReservationResponse.from(reservation, labelOf(reservation));
    }

    private void check(ReservationRequest request, ReservationRequest.Item item,
            Long cityId, ResourceStatus status, int owned, String label) {
        currentUser.requireAdminOf(cityId);
        if (status == ResourceStatus.MAINTENANCE || status == ResourceStatus.OUT_OF_SERVICE) {
            throw new ConflictException(label + " cannot be used: " + status);
        }
        long taken = reservations.countReserved(
                item.resourceType(), item.resourceId(), request.startDate(), request.endDate());
        if (taken + item.quantity() > owned) {
            throw new ConflictException(label + " is already reserved for this period");
        }
    }

    private String labelOf(ResourceReservation reservation) {
        Long id = reservation.getResourceId();
        return reservation.getResourceType() == ResourceType.VEHICLE
                ? vehicles.findById(id)
                        .map(v -> v.getBrand() + " " + v.getModel() + " (" + v.getRegistrationNumber() + ")").orElse(null)
                : equipment.findById(id).map(Equipment::getName).orElse(null);
    }

    private Long cityOf(ResourceReservation reservation) {
        Long id = reservation.getResourceId();
        return reservation.getResourceType() == ResourceType.VEHICLE
                ? vehicles.findById(id).map(Vehicle::getCityId).orElse(null)
                : equipment.findById(id).map(Equipment::getCityId).orElse(null);
    }
}
