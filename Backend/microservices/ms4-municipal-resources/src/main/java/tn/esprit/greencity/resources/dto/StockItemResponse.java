package tn.esprit.greencity.resources.dto;

import tn.esprit.greencity.resources.entity.StockItem;

public record StockItemResponse(
        Long id, String name, String description, Integer quantityAvailable, Integer minimumQuantity, String unit,
        boolean low) {

    public static StockItemResponse from(StockItem item) {
        return new StockItemResponse(item.getId(), item.getName(), item.getDescription(), item.getQuantityAvailable(),
                item.getMinimumQuantity(), item.getUnit(), item.isLow());
    }
}
