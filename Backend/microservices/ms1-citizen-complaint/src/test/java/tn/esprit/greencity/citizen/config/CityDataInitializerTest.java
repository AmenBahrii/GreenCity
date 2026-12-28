package tn.esprit.greencity.citizen.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.context.annotation.Profile;
import tn.esprit.greencity.citizen.entity.City;
import tn.esprit.greencity.citizen.repository.CityRepository;

class CityDataInitializerTest {

    @Test
    @SuppressWarnings("unchecked")
    void seedsThreeActiveCitiesWhenTableIsEmpty() {
        CityRepository repository = mock(CityRepository.class);
        when(repository.count()).thenReturn(0L);

        new CityDataInitializer(repository).run(new DefaultApplicationArguments());

        ArgumentCaptor<List<City>> captor = ArgumentCaptor.forClass(List.class);
        verify(repository).saveAll(captor.capture());
        assertThat(captor.getValue()).hasSize(3);
        assertThat(captor.getValue()).allMatch(City::isActive);
    }

    @Test
    void doesNotSeedWhenTableIsNotEmpty() {
        CityRepository repository = mock(CityRepository.class);
        when(repository.count()).thenReturn(1L);

        new CityDataInitializer(repository).run(new DefaultApplicationArguments());

        verify(repository, never()).saveAll(anyList());
    }

    @Test
    void excludesDockerAndTestProfiles() {
        Profile profile = CityDataInitializer.class.getAnnotation(Profile.class);

        assertThat(profile).isNotNull();
        assertThat(profile.value()).containsExactly("!docker & !test");
    }
}
