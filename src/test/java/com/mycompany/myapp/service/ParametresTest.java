package com.mycompany.myapp.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.mycompany.myapp.repository.ParametreRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;

class ParametresTest {

    private final ParametreRepository repository = mock(ParametreRepository.class);
    private final Parametres parametres = new Parametres(repository);

    @Test
    void uneValeurAbsenteVideOuIllisibleRendLeDefaut() {
        when(repository.findValeurByCode("ABSENT")).thenReturn(Optional.empty());
        when(repository.findValeurByCode("VIDE")).thenReturn(Optional.of(" "));
        when(repository.findValeurByCode("TEXTE")).thenReturn(Optional.of("quinze"));
        when(repository.findValeurByCode("AGE")).thenReturn(Optional.of(" 62 "));

        assertThat(parametres.entier("ABSENT", 60)).isEqualTo(60);
        assertThat(parametres.entier("VIDE", 60)).isEqualTo(60);
        assertThat(parametres.entier("TEXTE", 60)).isEqualTo(60);
        assertThat(parametres.entier("AGE", 60)).isEqualTo(62);
    }

    @Test
    void unReglageModifieSortDuCache() {
        ConcurrentMapCacheManager caches = new ConcurrentMapCacheManager(ParametreRepository.VALEURS_CACHE);
        caches.getCache(ParametreRepository.VALEURS_CACHE).put("AGE", "60");

        Parametres.oublier(caches, "AGE");

        assertThat(caches.getCache(ParametreRepository.VALEURS_CACHE).get("AGE")).isNull();
    }
}
