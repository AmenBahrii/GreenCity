package tn.esprit.greencity.resources.config;

import java.util.List;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import tn.esprit.greencity.resources.entity.Equipment;
import tn.esprit.greencity.resources.entity.Vehicle;
import tn.esprit.greencity.resources.entity.VehicleType;
import tn.esprit.greencity.resources.repository.EquipmentRepository;
import tn.esprit.greencity.resources.repository.VehicleRepository;

/** Sample vehicles and equipment when the tables are empty. City ids 1 and 2 are Tunis and Ariana in MS1. */
@Component
@Profile("!test")
public class SampleDataInitializer implements ApplicationRunner {

    private static final long TUNIS = 1;
    private static final long ARIANA = 2;

    private final VehicleRepository vehicles;
    private final EquipmentRepository equipment;

    public SampleDataInitializer(VehicleRepository vehicles, EquipmentRepository equipment) {
        this.vehicles = vehicles;
        this.equipment = equipment;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (vehicles.count() > 0 || equipment.count() > 0) {
            return;
        }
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
