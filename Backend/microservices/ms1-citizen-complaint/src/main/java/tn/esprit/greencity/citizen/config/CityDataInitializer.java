package tn.esprit.greencity.citizen.config;

import java.util.List;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import tn.esprit.greencity.citizen.entity.City;
import tn.esprit.greencity.citizen.repository.CityRepository;

/**
 * Seeds sample municipalities when the table is empty. Their ids (1, 2, 3) are the ones the
 * test administrators of the Keycloak realm file are attached to.
 */
@Component
@Profile("!test")
public class CityDataInitializer implements ApplicationRunner {

    private final CityRepository cityRepository;

    public CityDataInitializer(CityRepository cityRepository) {
        this.cityRepository = cityRepository;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (cityRepository.count() > 0) {
            return;
        }
        cityRepository.saveAll(List.of(
                new City("Tunis", "Tunis", "Avenue Habib Bourguiba, Municipalité de Tunis", "1000", true),
                new City("Ariana", "Ariana", "Avenue Habib Bourguiba, Municipalité de l'Ariana", "2080", true),
                new City("Sfax", "Sfax", "Avenue Hédi Chaker, Municipalité de Sfax", "3000", true)
        ));
    }
}
