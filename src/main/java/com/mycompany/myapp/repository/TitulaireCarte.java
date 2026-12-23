package com.mycompany.myapp.repository;

/** De quoi traiter une carte en lot, et nommer son titulaire si elle est refusee, sans lire sa photo. */
public interface TitulaireCarte {
    /** Le titulaire quand la carte reste a etablir, la carte elle-meme quand elle attend un visa. */
    Long getId();

    /** Le matricule de l'agent, y compris pour un ayant droit : c'est par lui qu'on retrouve la famille. */
    String getMatricule();

    String getNom();

    String getPrenom();
}
