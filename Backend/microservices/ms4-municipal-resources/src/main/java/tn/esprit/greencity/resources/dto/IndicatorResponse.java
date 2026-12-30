package tn.esprit.greencity.resources.dto;

import java.time.LocalDateTime;
import tn.esprit.greencity.resources.entity.EnvironmentalIndicator;
import tn.esprit.greencity.resources.entity.IndicatorType;

public record IndicatorResponse(IndicatorType indicatorType, String period, Double value, String unit,
        LocalDateTime calculationDate) {

    public static IndicatorResponse from(EnvironmentalIndicator indicator) {
        return new IndicatorResponse(indicator.getIndicatorType(), indicator.getPeriod(), indicator.getValue(),
                indicator.getUnit(), indicator.getCalculationDate());
    }
}
