package tn.esprit.greencity.operations.entity;

public enum OperationType {
    TREE_CARE,
    WASTE_COLLECTION,
    BIN_MAINTENANCE,
    ROAD_REPAIR,
    STREET_CLEANING,
    GENERAL_MAINTENANCE;

    /** From a ProblemCategory of MS1; a category this service does not know yet is general maintenance. */
    public static OperationType forCategory(String category) {
        return switch (category) {
            case "DAMAGED_TREE" -> TREE_CARE;
            case "ILLEGAL_DUMPING", "OVERFLOWING_BIN" -> WASTE_COLLECTION;
            case "ROAD_DAMAGE" -> ROAD_REPAIR;
            case "STREET_CLEANING" -> STREET_CLEANING;
            default -> GENERAL_MAINTENANCE;
        };
    }
}
