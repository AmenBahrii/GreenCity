package tn.esprit.greencity.resources.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.greencity.resources.dto.MaintenanceRequest;
import tn.esprit.greencity.resources.dto.MaintenanceResponse;
import tn.esprit.greencity.resources.dto.MaintenanceUpdateRequest;
import tn.esprit.greencity.resources.service.MaintenanceService;

@RestController
@RequestMapping("/api/v1/maintenance")
@Tag(name = "Maintenance")
public class MaintenanceController {

    private final MaintenanceService maintenanceService;

    public MaintenanceController(MaintenanceService maintenanceService) {
        this.maintenanceService = maintenanceService;
    }

    @GetMapping
    @Operation(summary = "List the maintenance of the city's vehicles and equipment (ADMIN)")
    public List<MaintenanceResponse> findAll() {
        return maintenanceService.findAll();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Plan the maintenance of a vehicle or equipment (ADMIN of the city)")
    public MaintenanceResponse plan(@Valid @RequestBody MaintenanceRequest request) {
        return maintenanceService.plan(request);
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Start, complete or cancel it; the resource cannot be reserved while in progress (ADMIN of the city)")
    public MaintenanceResponse update(@PathVariable Long id, @Valid @RequestBody MaintenanceUpdateRequest request) {
        return maintenanceService.update(id, request);
    }
}
