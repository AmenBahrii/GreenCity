package tn.esprit.greencity.resources.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.greencity.resources.dto.EquipmentRequest;
import tn.esprit.greencity.resources.dto.EquipmentResponse;
import tn.esprit.greencity.resources.dto.StatusRequest;
import tn.esprit.greencity.resources.dto.VehicleRequest;
import tn.esprit.greencity.resources.dto.VehicleResponse;
import tn.esprit.greencity.resources.service.FleetService;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Vehicles and equipment")
public class FleetController {

    private final FleetService fleetService;

    public FleetController(FleetService fleetService) {
        this.fleetService = fleetService;
    }

    @GetMapping("/vehicles")
    @Operation(summary = "List the city's vehicles; with from and to, also whether each is free (ADMIN)")
    public List<VehicleResponse> findVehicles(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to) {
        return fleetService.findVehicles(from, to);
    }

    @PostMapping("/vehicles")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a vehicle to the administrator's city (ADMIN)")
    public VehicleResponse createVehicle(@Valid @RequestBody VehicleRequest request) {
        return fleetService.createVehicle(request);
    }

    @PatchMapping("/vehicles/{id}/status")
    @Operation(summary = "Change a vehicle's status (ADMIN of the city)")
    public VehicleResponse changeVehicleStatus(@PathVariable Long id, @Valid @RequestBody StatusRequest request) {
        return fleetService.changeVehicleStatus(id, request.status());
    }

    @GetMapping("/equipment")
    @Operation(summary = "List the city's equipment; with from and to, also how many are free (ADMIN)")
    public List<EquipmentResponse> findEquipment(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to) {
        return fleetService.findEquipment(from, to);
    }

    @PostMapping("/equipment")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add equipment to the administrator's city (ADMIN)")
    public EquipmentResponse createEquipment(@Valid @RequestBody EquipmentRequest request) {
        return fleetService.createEquipment(request);
    }

    @PatchMapping("/equipment/{id}/status")
    @Operation(summary = "Change the status of equipment (ADMIN of the city)")
    public EquipmentResponse changeEquipmentStatus(@PathVariable Long id, @Valid @RequestBody StatusRequest request) {
        return fleetService.changeEquipmentStatus(id, request.status());
    }
}
