package tn.esprit.greencity.citizen.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tn.esprit.greencity.citizen.dto.CityRequest;
import tn.esprit.greencity.citizen.dto.CityResponse;
import tn.esprit.greencity.citizen.service.CityService;

@RestController
@RequestMapping("/api/v1/cities")
@Tag(name = "Cities", description = "Municipality management endpoints")
public class CityController {

    private final CityService cityService;

    public CityController(CityService cityService) {
        this.cityService = cityService;
    }

    @GetMapping
    @Operation(summary = "List cities", description = "Returns active cities by default. ADMIN can pass includeInactive=true.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Cities retrieved"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid access token"),
            @ApiResponse(responseCode = "403", description = "Forbidden (invalid role or non-admin requesting inactive cities)")
    })
    public ResponseEntity<List<CityResponse>> findAll(
            @RequestParam(defaultValue = "false") boolean includeInactive) {
        return ResponseEntity.ok(cityService.findAll(includeInactive));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get city by id")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "City found"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid access token"),
            @ApiResponse(responseCode = "403", description = "Invalid role"),
            @ApiResponse(responseCode = "404", description = "City not found")
    })
    public ResponseEntity<CityResponse> findById(@PathVariable Long id) {
        return ResponseEntity.ok(cityService.findById(id));
    }

    @PostMapping
    @Operation(summary = "Create a city (ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "City created"),
            @ApiResponse(responseCode = "400", description = "Validation error"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid access token"),
            @ApiResponse(responseCode = "403", description = "ADMIN role required"),
            @ApiResponse(responseCode = "409", description = "Duplicate city name and postal code")
    })
    public ResponseEntity<CityResponse> create(@Valid @RequestBody CityRequest request) {
        CityResponse created = cityService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update a city (ADMIN of this city)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "City updated"),
            @ApiResponse(responseCode = "400", description = "Validation error"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid access token"),
            @ApiResponse(responseCode = "403", description = "ADMIN role required"),
            @ApiResponse(responseCode = "404", description = "City not found"),
            @ApiResponse(responseCode = "409", description = "Duplicate city name and postal code")
    })
    public ResponseEntity<CityResponse> update(@PathVariable Long id, @Valid @RequestBody CityRequest request) {
        return ResponseEntity.ok(cityService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Deactivate a city (ADMIN of this city)", description = "Soft-deletes the city by setting isActive=false.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "City deactivated"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid access token"),
            @ApiResponse(responseCode = "403", description = "ADMIN role required"),
            @ApiResponse(responseCode = "404", description = "City not found")
    })
    public ResponseEntity<Void> deactivate(@PathVariable Long id) {
        cityService.deactivate(id);
        return ResponseEntity.noContent().build();
    }
}
