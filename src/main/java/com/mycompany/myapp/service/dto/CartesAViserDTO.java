package com.mycompany.myapp.service.dto;

import com.mycompany.myapp.domain.enumeration.StatutValidationCarte;
import java.io.Serializable;

/**
 * Les cartes d'une region auxquelles le compte connecte peut donner un visa.
 *
 * @param etape le visa attendu.
 * @param nombre le nombre de cartes.
 * @param sansPhoto parmi elles, celles dont le titulaire n'a pas de photo.
 * @param derniere la plus recente : le visa groupe ne va pas au-dela de ce qui a ete annonce.
 */
public record CartesAViserDTO(StatutValidationCarte etape, long nombre, long sansPhoto, Long derniere) implements Serializable {}
