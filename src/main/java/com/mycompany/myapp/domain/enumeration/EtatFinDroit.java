package com.mycompany.myapp.domain.enumeration;

/** Ou en est une fin de droit. */
public enum EtatFinDroit {
    /** Decidee, pas encore effective : sa date d'effet est a venir. */
    PROGRAMMEE,
    /** Effective : le statut du beneficiaire a change. */
    APPLIQUEE,
    /** Retiree avant d'avoir pris effet. */
    ANNULEE,
    /** Effective, puis levee par une reintegration. */
    LEVEE,
}
