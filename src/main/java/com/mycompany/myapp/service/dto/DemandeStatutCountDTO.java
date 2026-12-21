package com.mycompany.myapp.service.dto;

import com.mycompany.myapp.domain.enumeration.StatutDemande;

/** Effectif des demandes regroupées par statut. */
public record DemandeStatutCountDTO(StatutDemande statut, Long nombre) {}
