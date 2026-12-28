package tn.esprit.greencity.hr.dto;

import tn.esprit.greencity.hr.entity.Specialty;

public record SpecialtyResponse(Long id, String name, String description) {

    public static SpecialtyResponse from(Specialty specialty) {
        return new SpecialtyResponse(specialty.getId(), specialty.getName(), specialty.getDescription());
    }
}
