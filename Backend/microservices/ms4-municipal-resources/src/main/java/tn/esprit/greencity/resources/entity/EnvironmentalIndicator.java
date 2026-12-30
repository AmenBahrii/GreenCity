package tn.esprit.greencity.resources.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;

/** One figure of a city for one month, for example 1200 kg of waste collected in 2026-12. */
@Entity
@Table(name = "environmental_indicators",
        uniqueConstraints = @UniqueConstraint(columnNames = {"city_id", "indicator_type", "indicator_period"}))
public class EnvironmentalIndicator {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Id of a City in MS1. */
    @Column(name = "city_id", nullable = false)
    private Long cityId;

    @Enumerated(EnumType.STRING)
    @Column(name = "indicator_type", nullable = false, length = 30)
    private IndicatorType indicatorType;

    /** Year and month, like 2026-12. "period" and "value" are reserved words in some databases. */
    @Column(name = "indicator_period", nullable = false, length = 7)
    private String period;

    @Column(name = "indicator_value", nullable = false)
    private Double value = 0.0;

    @Column(nullable = false, length = 20)
    private String unit;

    @Column(name = "calculation_date", nullable = false)
    private LocalDateTime calculationDate;

    protected EnvironmentalIndicator() {
    }

    public EnvironmentalIndicator(Long cityId, IndicatorType indicatorType, String period) {
        this.cityId = cityId;
        this.indicatorType = indicatorType;
        this.period = period;
        this.unit = indicatorType.getUnit();
    }

    public void setValue(double value) {
        this.value = value;
        this.calculationDate = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Long getCityId() {
        return cityId;
    }

    public IndicatorType getIndicatorType() {
        return indicatorType;
    }

    public String getPeriod() {
        return period;
    }

    public Double getValue() {
        return value;
    }

    public String getUnit() {
        return unit;
    }

    public LocalDateTime getCalculationDate() {
        return calculationDate;
    }
}
