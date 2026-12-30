package tn.esprit.greencity.resources.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.greencity.resources.dto.StockItemRequest;
import tn.esprit.greencity.resources.dto.StockItemResponse;
import tn.esprit.greencity.resources.dto.StockMovementRequest;
import tn.esprit.greencity.resources.dto.StockMovementResponse;
import tn.esprit.greencity.resources.service.StockService;

@RestController
@RequestMapping("/api/v1/stock")
@Tag(name = "Stock")
public class StockController {

    private final StockService stockService;

    public StockController(StockService stockService) {
        this.stockService = stockService;
    }

    @GetMapping
    @Operation(summary = "List the stock of the city (ADMIN), or of the city of one's own task (EMPLOYEE, with taskId)")
    public List<StockItemResponse> findAll(@RequestParam(required = false) Long taskId) {
        return stockService.findAll(taskId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add an item to the stock of the administrator's city (ADMIN)")
    public StockItemResponse create(@Valid @RequestBody StockItemRequest request) {
        return stockService.create(request);
    }

    @GetMapping("/{id}/movements")
    @Operation(summary = "List the last movements of an item (ADMIN of the city)")
    public List<StockMovementResponse> findMovements(@PathVariable Long id) {
        return stockService.findMovements(id);
    }

    @PostMapping("/{id}/movements")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Bring in or take out: 409 if there is not enough "
            + "(ADMIN of the city; EMPLOYEE only OUT, for their own task in progress)")
    public StockItemResponse move(@PathVariable Long id, @Valid @RequestBody StockMovementRequest request) {
        return stockService.move(id, request);
    }
}
