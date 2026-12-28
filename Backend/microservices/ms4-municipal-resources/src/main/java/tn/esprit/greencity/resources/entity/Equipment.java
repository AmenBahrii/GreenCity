package tn.esprit.greencity.resources.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "equipment")
public class Equipment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 80)
    private String name;

    @Column(nullable = false, length = 60)
    private String category;

    /** How many the city owns. */
    @Column(nullable = false)
    private Integer quantity;

    /** "condition" is a reserved word in MySQL. */
    @Enumerated(EnumType.STRING)
    @Column(name = "equipment_condition", nullable = false, length = 20)
    private ResourceStatus condition = ResourceStatus.AVAILABLE;

    /** Id of a City in MS1. */
    @Column(name = "city_id", nullable = false)
    private Long cityId;

    protected Equipment() {
    }

    public Equipment(String name, String category, Integer quantity, Long cityId) {
        this.name = name;
        this.category = category;
        this.quantity = quantity;
        this.cityId = cityId;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getCategory() {
        return category;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public ResourceStatus getCondition() {
        return condition;
    }

    public void setCondition(ResourceStatus condition) {
        this.condition = condition;
    }

    public Long getCityId() {
        return cityId;
    }
}
