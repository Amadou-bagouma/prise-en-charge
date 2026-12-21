package com.mycompany.myapp.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;
import org.hibernate.annotations.Immutable;

/** Enregistrement immuable d'une operation d'ecriture envoyee a l'API. */
@Entity
@Immutable
@Table(name = "journal_audit")
public class JournalAudit implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "sequenceGenerator")
    @SequenceGenerator(name = "sequenceGenerator")
    @Column(name = "id")
    private Long id;

    @Column(name = "date_action", nullable = false, updatable = false)
    private Instant dateAction;

    @Column(name = "utilisateur", length = 50, updatable = false)
    private String utilisateur;

    @Column(name = "methode_http", length = 10, nullable = false, updatable = false)
    private String methodeHttp;

    @Column(name = "ressource", length = 150, nullable = false, updatable = false)
    private String ressource;

    @Column(name = "identifiant_ressource", length = 100, updatable = false)
    private String identifiantRessource;

    @Column(name = "statut_http", nullable = false, updatable = false)
    private Integer statutHttp;

    @Column(name = "adresse_ip", length = 45, updatable = false)
    private String adresseIp;

    protected JournalAudit() {}

    public JournalAudit(
        Instant dateAction,
        String utilisateur,
        String methodeHttp,
        String ressource,
        String identifiantRessource,
        Integer statutHttp,
        String adresseIp
    ) {
        this.dateAction = dateAction;
        this.utilisateur = utilisateur;
        this.methodeHttp = methodeHttp;
        this.ressource = ressource;
        this.identifiantRessource = identifiantRessource;
        this.statutHttp = statutHttp;
        this.adresseIp = adresseIp;
    }

    public Long getId() {
        return id;
    }

    public Instant getDateAction() {
        return dateAction;
    }

    public String getUtilisateur() {
        return utilisateur;
    }

    public String getMethodeHttp() {
        return methodeHttp;
    }

    public String getRessource() {
        return ressource;
    }

    public String getIdentifiantRessource() {
        return identifiantRessource;
    }

    public Integer getStatutHttp() {
        return statutHttp;
    }

    public String getAdresseIp() {
        return adresseIp;
    }
}
