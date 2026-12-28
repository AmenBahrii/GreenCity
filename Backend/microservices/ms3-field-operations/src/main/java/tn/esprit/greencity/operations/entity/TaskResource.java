package tn.esprit.greencity.operations.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/** A vehicle or equipment of MS4 this task needs. Kept here so the reservation can be tried again later. */
@Embeddable
public record TaskResource(
        @Enumerated(EnumType.STRING) @Column(name = "resource_type", nullable = false, length = 20) ResourceType resourceType,
        @Column(name = "resource_id", nullable = false) Long resourceId,
        @Column(nullable = false) Integer quantity) {
}
