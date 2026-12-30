package tn.esprit.greencity.resources.service;

import java.time.YearMonth;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.greencity.resources.dto.IndicatorResponse;
import tn.esprit.greencity.resources.entity.EnvironmentalIndicator;
import tn.esprit.greencity.resources.entity.IndicatorType;
import tn.esprit.greencity.resources.repository.IndicatorRepository;
import tn.esprit.greencity.resources.security.CurrentUser;
import tn.esprit.greencity.resources.security.CurrentUser.Role;

/** Keeps the monthly figures of each city up to date, from the finished tasks of MS3 and from the bins. */
@Service
public class IndicatorService {

    private final IndicatorRepository indicators;
    private final CurrentUser currentUser;

    public IndicatorService(IndicatorRepository indicators, CurrentUser currentUser) {
        this.indicators = indicators;
        this.currentUser = currentUser;
    }

    /** The newest month first. */
    @Transactional(readOnly = true)
    public List<IndicatorResponse> findAll(String period) {
        Long cityId = currentUser.requireRole(Role.ADMIN).requireCity();
        return indicators.findByCityIdOrderByPeriodDescIndicatorTypeAsc(cityId).stream()
                .filter(indicator -> period == null || period.equals(indicator.getPeriod()))
                .map(IndicatorResponse::from)
                .toList();
    }

    @Transactional
    public void recordCompletedTask(Long cityId, boolean onTime, double wasteKg) {
        add(cityId, IndicatorType.TASKS_COMPLETED, 1);
        add(cityId, IndicatorType.TASKS_ON_TIME, onTime ? 1 : 0);
        add(cityId, IndicatorType.WASTE_COLLECTED, wasteKg);
    }

    /** The last average known in the month. */
    @Transactional
    public void recordBinFill(Long cityId, double average) {
        set(thisMonth(cityId, IndicatorType.AVERAGE_BIN_FILL), average);
    }

    private void add(Long cityId, IndicatorType type, double amount) {
        EnvironmentalIndicator indicator = thisMonth(cityId, type);
        set(indicator, indicator.getValue() + amount);
    }

    private void set(EnvironmentalIndicator indicator, double value) {
        indicator.setValue(Math.round(value * 10) / 10.0);
        indicators.save(indicator);
    }

    private EnvironmentalIndicator thisMonth(Long cityId, IndicatorType type) {
        String period = YearMonth.now().toString();
        return indicators.findByCityIdAndIndicatorTypeAndPeriod(cityId, type, period)
                .orElseGet(() -> new EnvironmentalIndicator(cityId, type, period));
    }
}
