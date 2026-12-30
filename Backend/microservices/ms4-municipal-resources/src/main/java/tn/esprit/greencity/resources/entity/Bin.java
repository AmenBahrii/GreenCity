package tn.esprit.greencity.resources.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A public waste container. */
@Entity
@Table(name = "bins")
public class Bin {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 30)
    private String reference;

    @Column(nullable = false)
    private Double latitude;

    @Column(nullable = false)
    private Double longitude;

    /** In litres. */
    @Column(nullable = false)
    private Integer capacity;

    /** In percent. */
    @Column(name = "fill_level", nullable = false)
    private Integer fillLevel = 0;

    /** "condition" is a reserved word in MySQL. */
    @Enumerated(EnumType.STRING)
    @Column(name = "bin_condition", nullable = false, length = 20)
    private BinCondition condition = BinCondition.GOOD;

    /** Id of a City in MS1. */
    @Column(name = "city_id", nullable = false)
    private Long cityId;

    protected Bin() {
    }

    public Bin(String reference, Double latitude, Double longitude, Integer capacity, Integer fillLevel, Long cityId) {
        this.reference = reference;
        this.latitude = latitude;
        this.longitude = longitude;
        this.capacity = capacity;
        this.fillLevel = fillLevel;
        this.cityId = cityId;
    }

    public void update(Integer fillLevel, BinCondition condition) {
        this.fillLevel = fillLevel;
        this.condition = condition;
    }

    public Long getId() {
        return id;
    }

    public String getReference() {
        return reference;
    }

    public Double getLatitude() {
        return latitude;
    }

    public Double getLongitude() {
        return longitude;
    }

    public Integer getCapacity() {
        return capacity;
    }

    public Integer getFillLevel() {
        return fillLevel;
    }

    public BinCondition getCondition() {
        return condition;
    }

    public Long getCityId() {
        return cityId;
    }
}
