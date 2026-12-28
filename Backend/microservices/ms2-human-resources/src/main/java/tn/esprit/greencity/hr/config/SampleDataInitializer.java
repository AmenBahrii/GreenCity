package tn.esprit.greencity.hr.config;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.stream.Stream;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import tn.esprit.greencity.hr.entity.Employee;
import tn.esprit.greencity.hr.entity.ExperienceLevel;
import tn.esprit.greencity.hr.entity.Specialty;
import tn.esprit.greencity.hr.repository.EmployeeRepository;
import tn.esprit.greencity.hr.repository.SpecialtyRepository;

/**
 * Sample specialties and employees when the tables are empty. City ids 1 and 2 are Tunis and Ariana in MS1;
 * employee1@greencity.local is the test employee of the Keycloak realm file.
 */
@Component
@Profile("!test")
public class SampleDataInitializer implements ApplicationRunner {

    private static final long TUNIS = 1;
    private static final long ARIANA = 2;

    private final EmployeeRepository employees;
    private final SpecialtyRepository specialties;

    public SampleDataInitializer(EmployeeRepository employees, SpecialtyRepository specialties) {
        this.employees = employees;
        this.specialties = specialties;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (specialties.count() > 0 || employees.count() > 0) {
            return;
        }
        // MS5 matches a complaint's category to these names
        Specialty waste = specialties.save(new Specialty("Waste collection", "Bins and illegal dumping"));
        Specialty trees = specialties.save(new Specialty("Tree care", "Pruning and removal"));
        Specialty roads = specialties.save(new Specialty("Road repair", "Potholes and pavements"));
        Specialty cleaning = specialties.save(new Specialty("Street cleaning", "Sweeping and washing"));
        Specialty water = specialties.save(new Specialty("Water network", "Leaks and pipes"));

        Employee employee1 = employee("Test", "Employee", "employee1@greencity.local", TUNIS);
        employee1.addSpecialty(waste, ExperienceLevel.SENIOR, true);
        employee1.addSpecialty(cleaning, ExperienceLevel.INTERMEDIATE, false);
        Employee sami = employee("Sami", "Trabelsi", "sami.trabelsi@greencity.local", TUNIS);
        sami.addSpecialty(waste, ExperienceLevel.JUNIOR, false);
        sami.addSpecialty(roads, ExperienceLevel.SENIOR, true);
        Employee leila = employee("Leila", "Ben Salah", "leila.bensalah@greencity.local", TUNIS);
        leila.addSpecialty(trees, ExperienceLevel.SENIOR, true);
        leila.addSpecialty(cleaning, ExperienceLevel.JUNIOR, false);
        Employee karim = employee("Karim", "Jaziri", "karim.jaziri@greencity.local", TUNIS);
        karim.addSpecialty(water, ExperienceLevel.INTERMEDIATE, true);
        Employee nour = employee("Nour", "Hammami", "nour.hammami@greencity.local", ARIANA);
        nour.addSpecialty(waste, ExperienceLevel.INTERMEDIATE, true);
        nour.addSpecialty(trees, ExperienceLevel.JUNIOR, false);
        employees.saveAll(List.of(employee1, sami, leila, karim, nour));
    }

    private static Employee employee(String firstName, String lastName, String email, long cityId) {
        Employee employee = new Employee(firstName, lastName, email, null, cityId, LocalDate.of(2024, 1, 15));
        Stream.of(DayOfWeek.values())
                .filter(day -> day != DayOfWeek.SUNDAY)
                .forEach(day -> employee.addSchedule(day, LocalTime.of(8, 0), LocalTime.of(16, 0), 60));
        return employee;
    }
}
