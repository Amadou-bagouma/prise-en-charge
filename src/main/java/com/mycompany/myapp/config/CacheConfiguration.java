package com.mycompany.myapp.config;

import java.time.Duration;
import org.ehcache.config.builders.*;
import org.ehcache.jsr107.Eh107Configuration;
import org.hibernate.cache.jcache.ConfigSettings;
import org.springframework.boot.cache.autoconfigure.JCacheManagerCustomizer;
import org.springframework.boot.hibernate.autoconfigure.HibernatePropertiesCustomizer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tech.jhipster.config.JHipsterProperties;

@Configuration
@EnableCaching
public class CacheConfiguration {

    /** Les comptes portent les droits : purges a chaque changement, ils sont en plus relus toutes les dix minutes. */
    private static final Duration DUREE_COMPTES = Duration.ofMinutes(10);

    /** Agents et ayants droit portent leur photo : en garder mille immobiliserait la memoire du serveur. */
    private static final long MAX_FICHES_AVEC_PHOTO = 200;

    private final javax.cache.configuration.Configuration<Object, Object> parDefaut;

    private final javax.cache.configuration.Configuration<Object, Object> comptes;

    private final javax.cache.configuration.Configuration<Object, Object> fichesAvecPhoto;

    public CacheConfiguration(JHipsterProperties jHipsterProperties) {
        var ehcache = jHipsterProperties.getCache().getEhcache();
        Duration duree = Duration.ofSeconds(ehcache.getTimeToLiveSeconds());

        parDefaut = configuration(ehcache.getMaxEntries(), duree);
        comptes = configuration(ehcache.getMaxEntries(), duree.compareTo(DUREE_COMPTES) < 0 ? duree : DUREE_COMPTES);
        fichesAvecPhoto = configuration(Math.min(ehcache.getMaxEntries(), MAX_FICHES_AVEC_PHOTO), duree);
    }

    private static javax.cache.configuration.Configuration<Object, Object> configuration(long entrees, Duration duree) {
        return Eh107Configuration.fromEhcacheCacheConfiguration(
            CacheConfigurationBuilder.newCacheConfigurationBuilder(Object.class, Object.class, ResourcePoolsBuilder.heap(entrees))
                .withExpiry(ExpiryPolicyBuilder.timeToLiveExpiration(duree))
                .build()
        );
    }

    @Bean
    public HibernatePropertiesCustomizer hibernatePropertiesCustomizer(javax.cache.CacheManager cacheManager) {
        return hibernateProperties -> hibernateProperties.put(ConfigSettings.CACHE_MANAGER, cacheManager);
    }

    @Bean
    public JCacheManagerCustomizer cacheManagerCustomizer() {
        return cm -> {
            createCache(cm, com.mycompany.myapp.repository.UserRepository.USERS_BY_LOGIN_CACHE, comptes);
            createCache(cm, com.mycompany.myapp.repository.UserRepository.USERS_BY_EMAIL_CACHE, comptes);
            createCache(cm, com.mycompany.myapp.repository.ParametreRepository.VALEURS_CACHE, comptes);
            createCache(cm, com.mycompany.myapp.domain.User.class.getName(), comptes);
            createCache(cm, com.mycompany.myapp.domain.Authority.class.getName(), comptes);
            createCache(cm, com.mycompany.myapp.domain.User.class.getName() + ".authorities", comptes);
            createCache(cm, com.mycompany.myapp.domain.Profil.class.getName(), comptes);
            createCache(cm, com.mycompany.myapp.domain.Profil.class.getName() + ".authorities", comptes);
            createCache(cm, com.mycompany.myapp.domain.Agent.class.getName(), fichesAvecPhoto);
            createCache(cm, com.mycompany.myapp.domain.AyantDroit.class.getName(), fichesAvecPhoto);
            createCache(cm, com.mycompany.myapp.domain.Gestion.class.getName());
            createCache(cm, com.mycompany.myapp.domain.Region.class.getName());
            createCache(cm, com.mycompany.myapp.domain.Direction.class.getName());
            createCache(cm, com.mycompany.myapp.domain.Fonction.class.getName());
            createCache(cm, com.mycompany.myapp.domain.TypeSoin.class.getName());
            createCache(cm, com.mycompany.myapp.domain.TypeSoin.class.getName() + ".demandes");
            createCache(cm, com.mycompany.myapp.domain.TypeSoin.class.getName() + ".piecesRequises");
            createCache(cm, com.mycompany.myapp.domain.EtablissementSante.class.getName());
            createCache(cm, com.mycompany.myapp.domain.DemandePriseEnCharge.class.getName());
            createCache(cm, com.mycompany.myapp.domain.DemandePriseEnCharge.class.getName() + ".typeSoins");
            createCache(cm, com.mycompany.myapp.domain.CarteBeneficiaire.class.getName());
            createCache(cm, com.mycompany.myapp.domain.Tache.class.getName());
            createCache(cm, com.mycompany.myapp.domain.BoiteReception.class.getName());
            createCache(cm, com.mycompany.myapp.domain.Notification.class.getName());
            createCache(cm, com.mycompany.myapp.domain.HistoriqueAction.class.getName());
            // PieceJustificative n'a pas de cache : chaque entree y garderait le document entier en memoire.
            // jhipster-needle-ehcache-add-entry
        };
    }

    private void createCache(javax.cache.CacheManager cm, String cacheName) {
        createCache(cm, cacheName, parDefaut);
    }

    private void createCache(
        javax.cache.CacheManager cm,
        String cacheName,
        javax.cache.configuration.Configuration<Object, Object> configuration
    ) {
        javax.cache.Cache<Object, Object> cache = cm.getCache(cacheName);
        if (cache != null) {
            cache.clear();
        } else {
            cm.createCache(cacheName, configuration);
            // Sans releve, l'ecran « Metriques » affiche zero partout et rien ne dit si un cache sert.
            cm.enableStatistics(cacheName, true);
        }
    }
}
