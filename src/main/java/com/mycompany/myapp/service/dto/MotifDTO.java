package com.mycompany.myapp.service.dto;

import jakarta.validation.constraints.Size;

/** Un motif ou une observation libre, pour annuler une fin de droit ou reintegrer un ayant droit. */
public record MotifDTO(@Size(max = 500) String motif) {}
