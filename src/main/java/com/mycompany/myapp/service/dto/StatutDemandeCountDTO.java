package com.mycompany.myapp.service.dto;

import com.mycompany.myapp.domain.enumeration.StatutDemande;

/** Aggregated number of demands for one workflow status. */
public record StatutDemandeCountDTO(StatutDemande statut, Long nombre) {}
