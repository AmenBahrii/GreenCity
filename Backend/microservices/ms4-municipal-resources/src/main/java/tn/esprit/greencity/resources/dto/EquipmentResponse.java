package tn.esprit.greencity.resources.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import tn.esprit.greencity.resources.entity.Equipment;
import tn.esprit.greencity.resources.entity.ResourceStatus;

/** "freeForPeriod" is present only when the request names a period. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record EquipmentResponse(
        Long id, String name, String category, Integer quantity,
        ResourceStatus condition, Long cityId, Long freeForPeriod) {

    public static EquipmentResponse from(Equipment equipment, Long freeForPeriod) {
        return new EquipmentResponse(equipment.getId(), equipment.getName(), equipment.getCategory(),
                equipment.getQuantity(), equipment.getCondition(), equipment.getCityId(), freeForPeriod);
    }
}
