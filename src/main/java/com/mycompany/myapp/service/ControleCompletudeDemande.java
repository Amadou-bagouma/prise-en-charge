package com.mycompany.myapp.service;

import com.mycompany.myapp.domain.DemandePriseEnCharge;
import com.mycompany.myapp.domain.enumeration.TypeBeneficiaire;
import com.mycompany.myapp.repository.PieceJustificativeRepository;
import com.mycompany.myapp.web.rest.errors.BadRequestAlertException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Vérifie les éléments nécessaires avant qu'un dossier entre dans le circuit de validation. */
@Service
@Transactional(readOnly = true)
public class ControleCompletudeDemande {

    private static final String ENTITY_NAME = "demandePriseEnCharge";

    private final PieceJustificativeRepository pieceJustificativeRepository;

    public ControleCompletudeDemande(PieceJustificativeRepository pieceJustificativeRepository) {
        this.pieceJustificativeRepository = pieceJustificativeRepository;
    }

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
        Set<String> piecesRequises = new LinkedHashSet<>();
        if (demande.getTypeSoins() != null) {
            demande.getTypeSoins().forEach(typeSoin -> {
                if (typeSoin.getPiecesRequises() != null) {
                    typeSoin
                        .getPiecesRequises()
                        .stream()
                        .filter(piece -> piece != null && !piece.isBlank())
                        .forEach(piecesRequises::add);
                }
            });
        }

        if (piecesRequises.isEmpty()) {
            if (demande.getId() == null || !pieceJustificativeRepository.existsByDemande_IdAndContenuIsNotNull(demande.getId())) {
                manquants.add("pièce justificative");
            }
        } else if (demande.getId() == null) {
            piecesRequises.forEach(piece -> manquants.add("pièce requise : " + piece));
        } else {
            Set<String> piecesDeposees = new LinkedHashSet<>(
                pieceJustificativeRepository.findNaturesByDemandeIdAndContenuIsNotNull(demande.getId())
            );
            piecesRequises
                .stream()
                .filter(piece -> !piecesDeposees.contains(piece))
                .forEach(piece -> manquants.add("pièce requise : " + piece));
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
