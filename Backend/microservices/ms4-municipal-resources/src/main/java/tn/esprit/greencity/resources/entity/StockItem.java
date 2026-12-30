package tn.esprit.greencity.resources.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/** Something the city uses up, such as bin bags. */
@Entity
@Table(name = "stock_items", uniqueConstraints = @UniqueConstraint(columnNames = {"city_id", "name"}))
public class StockItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 80)
    private String name;

    @Column(length = 300)
    private String description;

    @Column(name = "quantity_available", nullable = false)
    private Integer quantityAvailable;

    /** Below this, the item has to be ordered again. */
    @Column(name = "minimum_quantity", nullable = false)
    private Integer minimumQuantity;

    @Column(nullable = false, length = 20)
    private String unit;

    /** Id of a City in MS1. */
    @Column(name = "city_id", nullable = false)
    private Long cityId;

    protected StockItem() {
    }

    public StockItem(String name, String description, Integer quantityAvailable, Integer minimumQuantity, String unit,
            Long cityId) {
        this.name = name;
        this.description = description;
        this.quantityAvailable = quantityAvailable;
        this.minimumQuantity = minimumQuantity;
        this.unit = unit;
        this.cityId = cityId;
    }

    public void add(int quantity) {
        this.quantityAvailable = Math.addExact(quantityAvailable, quantity);
    }

    public boolean isLow() {
        return quantityAvailable < minimumQuantity;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public Integer getQuantityAvailable() {
        return quantityAvailable;
    }

    public Integer getMinimumQuantity() {
        return minimumQuantity;
    }

    public String getUnit() {
        return unit;
    }

    public Long getCityId() {
        return cityId;
    }
}
