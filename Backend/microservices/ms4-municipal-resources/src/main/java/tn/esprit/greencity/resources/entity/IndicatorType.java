package tn.esprit.greencity.resources.entity;

public enum IndicatorType {
    TASKS_COMPLETED("tasks"),
    TASKS_ON_TIME("tasks"),
    WASTE_COLLECTED("kg"),
    AVERAGE_BIN_FILL("%");

    private final String unit;

    IndicatorType(String unit) {
        this.unit = unit;
    }

    public String getUnit() {
        return unit;
    }
}
