package tn.esprit.greencity.resources.dto;

import tn.esprit.greencity.resources.entity.Bin;
import tn.esprit.greencity.resources.entity.BinCondition;

public record BinResponse(
        Long id, String reference, Double latitude, Double longitude, Integer capacity, Integer fillLevel,
        BinCondition condition, Long cityId) {

    public static BinResponse from(Bin bin) {
        return new BinResponse(bin.getId(), bin.getReference(), bin.getLatitude(), bin.getLongitude(),
                bin.getCapacity(), bin.getFillLevel(), bin.getCondition(), bin.getCityId());
    }
}
