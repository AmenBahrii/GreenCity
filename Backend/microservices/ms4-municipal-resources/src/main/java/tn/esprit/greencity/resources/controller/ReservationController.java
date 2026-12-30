package tn.esprit.greencity.resources.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.greencity.resources.dto.ReservationRequest;
import tn.esprit.greencity.resources.dto.ReservationResponse;
import tn.esprit.greencity.resources.service.ReservationService;

@RestController
@RequestMapping("/api/v1/reservations")
@Tag(name = "Reservations")
public class ReservationController {

    private final ReservationService reservationService;

    public ReservationController(ReservationService reservationService) {
        this.reservationService = reservationService;
    }

    @GetMapping
    @Operation(summary = "List the confirmed reservations of a task (ADMIN, or the EMPLOYEE it is assigned to)")
    public List<ReservationResponse> findByTask(@RequestParam Long taskId) {
        return reservationService.findByTask(taskId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Reserve everything a task needs, or nothing: 409 if one is taken (ADMIN of the city)")
    public List<ReservationResponse> reserve(@Valid @RequestBody ReservationRequest request) {
        return reservationService.reserve(request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Cancel a reservation (ADMIN of the city)")
    public void cancel(@PathVariable Long id) {
        reservationService.cancel(id);
    }
}
