package tn.esprit.greencity.hr.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.greencity.hr.dto.DecisionRequest;
import tn.esprit.greencity.hr.dto.LeaveResponse;
import tn.esprit.greencity.hr.dto.SubmitLeaveRequest;
import tn.esprit.greencity.hr.service.LeaveService;

@RestController
@RequestMapping("/api/v1/leaves")
@Tag(name = "Leave")
public class LeaveController {

    private final LeaveService leaveService;

    public LeaveController(LeaveService leaveService) {
        this.leaveService = leaveService;
    }

    @GetMapping
    @Operation(summary = "List leave requests: those of the city (ADMIN) or one's own (EMPLOYEE)")
    public List<LeaveResponse> findAll() {
        return leaveService.findAll();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Ask for leave (EMPLOYEE)")
    public LeaveResponse submit(@Valid @RequestBody SubmitLeaveRequest request) {
        return leaveService.submit(request);
    }

    @PutMapping("/{id}/decision")
    @Operation(summary = "Approve or reject a pending request (ADMIN of the city)")
    public LeaveResponse decide(@PathVariable Long id, @Valid @RequestBody DecisionRequest request) {
        return leaveService.decide(id, request.approved());
    }

    @PutMapping("/{id}/cancel")
    @Operation(summary = "Cancel one's own request, before approved leave starts (EMPLOYEE)")
    public LeaveResponse cancel(@PathVariable Long id) {
        return leaveService.cancel(id);
    }
}
