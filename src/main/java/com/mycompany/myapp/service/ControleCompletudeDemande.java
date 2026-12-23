package com.mycompany.myapp.service;

import com.mycompany.myapp.domain.DemandePriseEnCharge;
import com.mycompany.myapp.domain.enumeration.TypeBeneficiaire;
import com.mycompany.myapp.web.rest.errors.BadRequestAlertException;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * Vérifie les éléments nécessaires avant qu'un dossier entre dans le circuit de validation.
 *
 * <p>Les pièces justificatives n'en font pas partie : elles peuvent être jointes après la
 * soumission, et leur absence ne doit pas retarder l'avis de l'infirmerie.
 */
@Service
public class ControleCompletudeDemande {

    private static final String ENTITY_NAME = "demandePriseEnCharge";

    public List<String> elementsManquants(DemandePriseEnCharge demande) {
        List<String> manquants = new ArrayList<>();
        TypeBeneficiaire typeBeneficiaire = demande.getTypeBeneficiaire();
        boolean beneficiaireRenseigne = switch (typeBeneficiaire == null ? null : typeBeneficiaire) {
            case AGENT -> demande.getAgent() != null && demande.getAgent().getId() != null;
            case AYANT_DROIT -> demande.getAyantDroit() != null && demande.getAyantDroit().getId() != null;
            case null -> false;
        };

        if (!beneficiaireRenseigne) {
            manquants.add("bénéficiaire");
        }
        if (demande.getTypeSoins() == null || demande.getTypeSoins().isEmpty()) {
            manquants.add("type de soins");
        }
        if (demande.getEtablissementSante() == null || demande.getEtablissementSante().getId() == null) {
            manquants.add("établissement de santé");
        }

        return manquants;
    }

    public void exigerCompletude(DemandePriseEnCharge demande) {
        List<String> manquants = elementsManquants(demande);
        if (!manquants.isEmpty()) {
            BadRequestAlertException refus = new BadRequestAlertException(
                "Dossier incomplet : " + String.join(", ", manquants),
                ENTITY_NAME,
                "completude.incomplete"
            );
            // La liste voyage a part du message : l'ecran doit pouvoir dire exactement quoi ajouter.
            refus.getBody().setProperty("elementsManquants", manquants);
            throw refus;
        }
    }
}
