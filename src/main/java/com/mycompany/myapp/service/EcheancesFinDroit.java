package com.mycompany.myapp.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Applique chaque nuit les fins de droit arrivees a echeance, et une fois au demarrage.
 *
 * <p>Le passage au demarrage rattrape les nuits ou le serveur etait arrete : une retraite au
 * 31 decembre ne doit pas attendre le prochain passage nocturne parce que le serveur a ete
 * redemarre le 2 janvier.
 */
@Component
public class EcheancesFinDroit {

    private static final Logger LOG = LoggerFactory.getLogger(EcheancesFinDroit.class);

    private final FinDroitService finDroitService;

    public EcheancesFinDroit(FinDroitService finDroitService) {
        this.finDroitService = finDroitService;
    }

    @Scheduled(cron = "0 15 1 * * ?")
    public void chaqueNuit() {
        traiter();
    }

    @EventListener(ApplicationReadyEvent.class)
    public void auDemarrage() {
        traiter();
    }

    private void traiter() {
        try {
            finDroitService.traiterEcheances();
        } catch (RuntimeException e) {
            // Un echec ne doit pas empecher le demarrage : il sera retente la nuit suivante.
            LOG.error("Echec du traitement des fins de droit", e);
        }
    }
}
