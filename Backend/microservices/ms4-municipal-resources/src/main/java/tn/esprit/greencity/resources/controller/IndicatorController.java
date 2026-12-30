package tn.esprit.greencity.resources.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.greencity.resources.dto.IndicatorResponse;
import tn.esprit.greencity.resources.service.IndicatorService;

@RestController
@RequestMapping("/api/v1/indicators")
@Tag(name = "Environmental indicators")
public class IndicatorController {

    private final IndicatorService indicatorService;

    public IndicatorController(IndicatorService indicatorService) {
        this.indicatorService = indicatorService;
    }

    @GetMapping
    @Operation(summary = "The monthly figures of the city; period is a month such as 2026-12 (ADMIN)")
    public List<IndicatorResponse> findAll(@RequestParam(required = false) String period) {
        return indicatorService.findAll(period);
    }
}
