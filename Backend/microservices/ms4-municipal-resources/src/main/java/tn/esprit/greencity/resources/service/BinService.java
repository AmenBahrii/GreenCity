package tn.esprit.greencity.resources.service;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.greencity.resources.dto.BinRequest;
import tn.esprit.greencity.resources.dto.BinResponse;
import tn.esprit.greencity.resources.dto.BinTelemetryRequest;
import tn.esprit.greencity.resources.entity.Bin;
import tn.esprit.greencity.resources.exception.ConflictException;
import tn.esprit.greencity.resources.exception.ResourceNotFoundException;
import tn.esprit.greencity.resources.repository.BinRepository;
import tn.esprit.greencity.resources.security.CurrentUser;
import tn.esprit.greencity.resources.security.CurrentUser.Role;

/** The bins of the administrator's city. */
@Service
public class BinService {

    private final BinRepository bins;
    private final IndicatorService indicatorService;
    private final CurrentUser currentUser;

    public BinService(BinRepository bins, IndicatorService indicatorService, CurrentUser currentUser) {
        this.bins = bins;
        this.indicatorService = indicatorService;
        this.currentUser = currentUser;
    }

    /** The fullest first. */
    @Transactional(readOnly = true)
    public List<BinResponse> findAll() {
        return bins.findByCityIdOrderByFillLevelDescReferenceAsc(myCity()).stream().map(BinResponse::from).toList();
    }

    @Transactional
    public BinResponse create(BinRequest request) {
        Long cityId = myCity();
        String reference = request.reference().trim();
        if (bins.existsByReferenceIgnoreCase(reference)) {
            throw new ConflictException("A bin already has the reference " + reference);
        }
        Bin bin = bins.saveAndFlush(new Bin(
                reference, request.latitude(), request.longitude(), request.capacity(), 0, cityId));
        indicatorService.recordBinFill(cityId, bins.averageFill(cityId));
        return BinResponse.from(bin);
    }

    @Transactional
    public BinResponse report(Long id, BinTelemetryRequest request) {
        currentUser.requireRole(Role.ADMIN);
        Bin bin = bins.findById(id).orElseThrow(() -> new ResourceNotFoundException("Bin not found with id: " + id));
        currentUser.requireAdminOf(bin.getCityId());
        bin.update(request.fillLevel(), request.condition() != null ? request.condition() : bin.getCondition());
        bins.flush();
        indicatorService.recordBinFill(bin.getCityId(), bins.averageFill(bin.getCityId()));
        return BinResponse.from(bin);
    }

    private Long myCity() {
        return currentUser.requireRole(Role.ADMIN).requireCity();
    }
}
