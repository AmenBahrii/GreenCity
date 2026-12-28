package tn.esprit.greencity.citizen.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.greencity.citizen.dto.CitizenProfileRequest;
import tn.esprit.greencity.citizen.dto.CitizenProfileResponse;
import tn.esprit.greencity.citizen.service.CitizenProfileService;

@RestController
@RequestMapping("/api/v1/citizens")
@Tag(name = "Citizen Profile", description = "Current citizen home-city profile endpoints")
public class CitizenProfileController {

    private final CitizenProfileService citizenProfileService;

    public CitizenProfileController(CitizenProfileService citizenProfileService) {
        this.citizenProfileService = citizenProfileService;
    }

    @GetMapping("/me")
    @Operation(summary = "Get current citizen profile (CITIZEN)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Profile retrieved"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid access token"),
            @ApiResponse(responseCode = "403", description = "CITIZEN role required"),
            @ApiResponse(responseCode = "404", description = "Profile not found")
    })
    public ResponseEntity<CitizenProfileResponse> getMyProfile() {
        return ResponseEntity.ok(citizenProfileService.getMyProfile());
    }

    @PutMapping("/me")
    @Operation(summary = "Create or update current citizen home city (CITIZEN)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Profile saved"),
            @ApiResponse(responseCode = "400", description = "Validation error"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid access token"),
            @ApiResponse(responseCode = "403", description = "CITIZEN role required"),
            @ApiResponse(responseCode = "404", description = "City not found"),
            @ApiResponse(responseCode = "409", description = "Selected city is inactive")
    })
    public ResponseEntity<CitizenProfileResponse> upsertMyProfile(@Valid @RequestBody CitizenProfileRequest request) {
        return ResponseEntity.ok(citizenProfileService.upsertMyProfile(request));
    }
}
