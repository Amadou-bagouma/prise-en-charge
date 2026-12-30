package com.mycompany.myapp.service.dto;

import com.mycompany.myapp.domain.enumeration.EtatFinDroit;
import com.mycompany.myapp.domain.enumeration.TypeFinDroit;
import java.io.Serializable;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Une fin de droit telle qu'elle s'affiche.
 *
 * <p>{@code id} est vide pour une fin de droit seulement prevue (enfant qui atteindra l'age
 * limite) : elle n'existe pas encore en base, elle sera posee le jour venu.
 */
public record FinDroitDTO(
    Long id,
    TypeFinDroit type,
    String libelleType,
    EtatFinDroit etat,
    LocalDate dateEffet,
    String reference,
    String observation,
    Long agentId,
    String agentMatricule,
    String agentNom,
    String agentPrenom,
    Long ayantDroitId,
    String ayantDroitNom,
    String ayantDroitPrenom,
    String ayantDroitLien,
    String creePar,
    Instant creeLe,
    Instant appliqueLe,
    Instant clotureLe,
    String cloturePar,
    String motifCloture,
    String decisionReintegration
) implements Serializable {}
