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
import tn.esprit.greencity.resources.dto.BinRequest;
import tn.esprit.greencity.resources.dto.BinResponse;
import tn.esprit.greencity.resources.dto.BinTelemetryRequest;
import tn.esprit.greencity.resources.service.BinService;

@RestController
@RequestMapping("/api/v1/bins")
@Tag(name = "Bins")
public class BinController {

    private final BinService binService;

    public BinController(BinService binService) {
        this.binService = binService;
    }

    @GetMapping
    @Operation(summary = "List the city's bins, the fullest first (ADMIN)")
    public List<BinResponse> findAll() {
        return binService.findAll();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a bin to the administrator's city (ADMIN)")
    public BinResponse create(@Valid @RequestBody BinRequest request) {
        return binService.create(request);
    }

    @PatchMapping("/{id}/telemetry")
    @Operation(summary = "Report how full a bin is, and its condition (ADMIN of the city)")
    public BinResponse report(@PathVariable Long id, @Valid @RequestBody BinTelemetryRequest request) {
        return binService.report(id, request);
    }
}
