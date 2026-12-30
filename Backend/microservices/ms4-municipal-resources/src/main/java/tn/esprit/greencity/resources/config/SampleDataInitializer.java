package tn.esprit.greencity.resources.config;

import java.util.List;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import tn.esprit.greencity.resources.entity.Bin;
import tn.esprit.greencity.resources.entity.Equipment;
import tn.esprit.greencity.resources.entity.StockItem;
import tn.esprit.greencity.resources.entity.Vehicle;
import tn.esprit.greencity.resources.entity.VehicleType;
import tn.esprit.greencity.resources.repository.BinRepository;
import tn.esprit.greencity.resources.repository.EquipmentRepository;
import tn.esprit.greencity.resources.repository.StockItemRepository;
import tn.esprit.greencity.resources.repository.VehicleRepository;

/** Sample resources, for each kind whose table is empty. City ids 1 and 2 are Tunis and Ariana in MS1. */
@Component
@Profile("!test")
public class SampleDataInitializer implements ApplicationRunner {

    private static final long TUNIS = 1;
    private static final long ARIANA = 2;

    private final VehicleRepository vehicles;
    private final EquipmentRepository equipment;
    private final BinRepository bins;
    private final StockItemRepository stock;

    public SampleDataInitializer(
            VehicleRepository vehicles, EquipmentRepository equipment, BinRepository bins, StockItemRepository stock) {
        this.vehicles = vehicles;
        this.equipment = equipment;
        this.bins = bins;
        this.stock = stock;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (vehicles.count() == 0 && equipment.count() == 0) {
            addFleet();
        }
        if (bins.count() == 0) {
            bins.saveAll(List.of(
                    new Bin("TUN-001", 36.8008, 10.1800, 1100, 85, TUNIS),
                    new Bin("TUN-002", 36.8065, 10.1815, 1100, 40, TUNIS),
                    new Bin("TUN-003", 36.7992, 10.1706, 240, 15, TUNIS),
                    new Bin("ARI-001", 36.8625, 10.1956, 1100, 60, ARIANA)));
        }
        if (stock.count() == 0) {
            stock.saveAll(List.of(
                    new StockItem("Bin bags", "120 litres", 200, 50, "bags", TUNIS),
                    new StockItem("Work gloves", null, 40, 20, "pairs", TUNIS),
                    new StockItem("Detergent", "For the pressure washer", 8, 10, "litres", TUNIS),
                    new StockItem("Bin bags", "120 litres", 100, 50, "bags", ARIANA)));
        }
    }

    private void addFleet() {
        vehicles.saveAll(List.of(
                new Vehicle("201 TU 1001", VehicleType.TRUCK, "Iveco", "Eurocargo", 8000, TUNIS),
                new Vehicle("201 TU 1002", VehicleType.PICKUP, "Isuzu", "D-Max", 1000, TUNIS),
                new Vehicle("201 TU 1003", VehicleType.CRANE, "Renault", "D16", 5000, TUNIS),
                new Vehicle("202 TU 2001", VehicleType.TRUCK, "Iveco", "Daily", 3500, ARIANA)));
        equipment.saveAll(List.of(
                new Equipment("Chainsaw", "Tree care", 3, TUNIS),
                new Equipment("Safety cones", "Safety", 40, TUNIS),
                new Equipment("Pressure washer", "Cleaning", 2, TUNIS),
                new Equipment("Chainsaw", "Tree care", 1, ARIANA)));
    }
}
