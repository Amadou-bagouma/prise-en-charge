package com.mycompany.myapp.domain.enumeration;

/**
 * Raison pour laquelle un agent ou un ayant droit cesse d'etre couvert.
 *
 * <p>Le statut ne dit que l'effet (radie, retraite, suspendu, decede) ; le type dit la cause, et
 * c'est elle qu'on demande au guichet. Chaque type porte le statut qu'il produit, pour que la
 * meme cause donne toujours le meme effet.
 */
public enum TypeFinDroit {
    // ------------------------------------------------------------ agent
    LICENCIEMENT("Licenciement", StatutAgent.RADIE, null),
    REVOCATION("Révocation", StatutAgent.RADIE, null),
    DEMISSION("Démission", StatutAgent.RADIE, null),
    FIN_CONTRAT("Fin de contrat", StatutAgent.RADIE, null),
    DEPART_RETRAITE("Départ à la retraite", StatutAgent.RETRAITE, null),
    /** Fin de droit temporaire : l'agent revient par une reintegration. */
    DISPONIBILITE("Mise en disponibilité", StatutAgent.SUSPENDU, null),
    /** Fin de droit temporaire : l'agent sert dans un autre organisme et revient par une reintegration. */
    DETACHEMENT("Détachement", StatutAgent.SUSPENDU, null),

    // ------------------------------------------------------------ ayant droit
    /** Posee par le systeme quand un enfant atteint l'age limite, ou a la main. */
    LIMITE_AGE("Limite d'âge atteinte", null, StatutAyantDroit.RADIE),
    DIVORCE("Divorce", null, StatutAyantDroit.RADIE),
    MARIAGE("Mariage de l'enfant", null, StatutAyantDroit.RADIE),

    // ------------------------------------------------------------ les deux
    DECES("Décès", StatutAgent.DECEDE, StatutAyantDroit.DECEDE),
    /** Toute autre cause : l'observation devient obligatoire. */
    AUTRE("Autre", StatutAgent.RADIE, StatutAyantDroit.RADIE);

    private final String libelle;
    private final StatutAgent statutAgent;
    private final StatutAyantDroit statutAyantDroit;

    TypeFinDroit(String libelle, StatutAgent statutAgent, StatutAyantDroit statutAyantDroit) {
        this.libelle = libelle;
        this.statutAgent = statutAgent;
        this.statutAyantDroit = statutAyantDroit;
    }

    public String getLibelle() {
        return libelle;
    }

    /** Le statut que prend l'agent, ou {@code null} si ce type ne s'applique pas a un agent. */
    public StatutAgent getStatutAgent() {
        return statutAgent;
    }

    /** Le statut que prend l'ayant droit, ou {@code null} si ce type ne s'applique pas a lui. */
    public StatutAyantDroit getStatutAyantDroit() {
        return statutAyantDroit;
    }

    public boolean pourAgent() {
        return statutAgent != null;
    }

    public boolean pourAyantDroit() {
        return statutAyantDroit != null;
    }

    /** Vrai si le droit est seulement suspendu : les cartes ne sont pas abregees. */
    public boolean temporaire() {
        return this == DISPONIBILITE || this == DETACHEMENT;
    }
}
