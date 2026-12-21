package com.mycompany.myapp.service.dto;

import java.time.Instant;

/** Read-only view of an audited API write. */
public record JournalAuditDTO(
    Long id,
    Instant dateAction,
    String utilisateur,
    String methodeHttp,
    String ressource,
    String identifiantRessource,
    Integer statutHttp,
    String adresseIp
) {}
