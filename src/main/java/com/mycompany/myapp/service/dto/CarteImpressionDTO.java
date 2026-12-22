package com.mycompany.myapp.service.dto;

import com.mycompany.myapp.domain.enumeration.TypeBeneficiaire;
import java.io.Serializable;
import java.time.LocalDate;

/**
 * Tout ce qui s'imprime sur une carte, en une seule lecture.
 *
 * <p>L'impression par region porte sur des centaines de cartes : relire la fiche de chaque
 * titulaire ferait autant d'allers-retours.
 */
public record CarteImpressionDTO(
    Long id,
    String numeroCarte,
    TypeBeneficiaire typeBeneficiaire,
    LocalDate dateDebutValidite,
    LocalDate dateFinValidite,
    String nom,
    String prenom,
    String fonction,
    LocalDate dateNaissance,
    String telephone,
    byte[] photo,
    String photoContentType
) implements Serializable {}
