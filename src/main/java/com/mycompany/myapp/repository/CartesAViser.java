package com.mycompany.myapp.repository;

import com.mycompany.myapp.domain.enumeration.StatutValidationCarte;

/** Les cartes d'une region qui attendent un meme visa. */
public interface CartesAViser {
    StatutValidationCarte getEtape();

    long getNombre();

    /** Parmi elles, celles dont le titulaire n'a pas de photo. */
    long getSansPhoto();

    /** L'identifiant de la plus recente. */
    Long getDerniere();
}
