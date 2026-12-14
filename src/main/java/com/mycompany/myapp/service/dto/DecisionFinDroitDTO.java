package com.mycompany.myapp.service.dto;

import com.mycompany.myapp.domain.enumeration.TypeFinDroit;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** Ce que saisit le gestionnaire pour mettre fin au droit d'un agent ou d'un ayant droit. */
public record DecisionFinDroitDTO(
    @NotNull TypeFinDroit type,
    @NotNull LocalDate dateEffet,
    @Size(max = 255) String reference,
    @Size(max = 1000) String observation
) {}
