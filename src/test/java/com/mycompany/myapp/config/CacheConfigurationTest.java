package com.mycompany.myapp.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.mycompany.myapp.domain.User;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import javax.cache.CacheManager;
import org.hibernate.annotations.Cache;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import tech.jhipster.config.JHipsterProperties;

/**
 * Une region de cache non declaree ne provoque aucune erreur : Hibernate la cree lui-meme, sans
 * limite de taille ni de duree. Ce test est le seul endroit ou l'oubli se voit.
 */
class CacheConfigurationTest {

    @Test
    void shouldDeclareEveryRegionUsedByTheEntities() throws Exception {
        CacheManager cacheManager = mock(CacheManager.class);
        ArgumentCaptor<String> declarees = ArgumentCaptor.forClass(String.class);

        new CacheConfiguration(new JHipsterProperties()).cacheManagerCustomizer().customize(cacheManager);

        verify(cacheManager, atLeastOnce()).createCache(declarees.capture(), any());
        assertThat(declarees.getAllValues()).containsAll(regionsDesEntites());
    }

    private static List<String> regionsDesEntites() throws ClassNotFoundException {
        var recherche = new ClassPathScanningCandidateComponentProvider(false);
        recherche.addIncludeFilter(new AnnotationTypeFilter(Cache.class));
        List<String> regions = new ArrayList<>();
        for (var candidat : recherche.findCandidateComponents(User.class.getPackageName())) {
            Class<?> entite = Class.forName(candidat.getBeanClassName());
            regions.add(entite.getName());
            for (Field champ : entite.getDeclaredFields()) {
                if (champ.isAnnotationPresent(Cache.class)) {
                    regions.add(entite.getName() + "." + champ.getName());
                }
            }
        }
        assertThat(regions).isNotEmpty();
        return regions;
    }
}
