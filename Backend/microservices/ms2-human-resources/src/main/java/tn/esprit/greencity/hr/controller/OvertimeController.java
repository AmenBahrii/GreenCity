package tn.esprit.greencity.hr.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.greencity.hr.dto.DecisionRequest;
import tn.esprit.greencity.hr.dto.OvertimeResponse;
import tn.esprit.greencity.hr.service.OvertimeService;

@RestController
@RequestMapping("/api/v1/overtime")
@Tag(name = "Overtime")
public class OvertimeController {

    private final OvertimeService overtimeService;

    public OvertimeController(OvertimeService overtimeService) {
        this.overtimeService = overtimeService;
    }

    @GetMapping
    @Operation(summary = "List overtime: that of the city (ADMIN) or one's own (EMPLOYEE)")
    public List<OvertimeResponse> findAll() {
        return overtimeService.findAll();
    }

    @PutMapping("/{id}/decision")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Approve overtime, or refuse and remove it (ADMIN of the city)")
    public void decide(@PathVariable Long id, @Valid @RequestBody DecisionRequest request) {
        overtimeService.decide(id, request.approved());
    }
}
