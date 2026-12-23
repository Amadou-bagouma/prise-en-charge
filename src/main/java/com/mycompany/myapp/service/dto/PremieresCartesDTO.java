package com.mycompany.myapp.service.dto;

import java.io.Serializable;

/**
 * Ce que l'etablissement des premieres cartes d'une region va produire.
 *
 * @param agents les cartes d'agents a etablir.
 * @param ayantsDroit les cartes d'ayants droit a etablir.
 * @param sansPhoto parmi elles, celles dont le titulaire n'a pas encore de photo.
 * @param nonVerifies les agents et ayants droit actifs laisses de cote, faute de dossier verifie.
 */
public record PremieresCartesDTO(long agents, long ayantsDroit, long sansPhoto, long nonVerifies) implements Serializable {}
