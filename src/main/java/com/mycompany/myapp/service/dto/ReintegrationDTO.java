package com.mycompany.myapp.service.dto;

import jakarta.validation.constraints.Size;

/** Ce que saisit le gestionnaire pour reintegrer un agent : la decision qui le reintegre et une observation libre. */
public record ReintegrationDTO(@Size(max = 255) String decision, @Size(max = 500) String motif) {}
