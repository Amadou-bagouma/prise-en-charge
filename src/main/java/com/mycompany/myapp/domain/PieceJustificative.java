package com.mycompany.myapp.domain;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;

/**
 * A PieceJustificative.
 *
 * <p>Volontairement hors du cache de second niveau : le document depose en fait partie, et mille pieces
 * de quelques mega-octets suffiraient a epuiser la memoire du serveur.
 */
@Entity
@Table(name = "piece_justificative")
@SuppressWarnings("common-java:DuplicatedBlocks")
public class PieceJustificative extends AbstractAuditingEntity<Long> implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "sequenceGenerator")
    @SequenceGenerator(name = "sequenceGenerator")
    @Column(name = "id")
    private Long id;

    @NotNull
    @Column(name = "nom_fichier", nullable = false)
    private String nomFichier;

    /**
     * Reference de classement du document d'origine, si le dossier papier existe encore.
     *
     * <p>N'est plus obligatoire depuis que le fichier lui-meme est depose : une piece numerisee
     * se suffit.
     */
    @Column(name = "chemin_fichier")
    private String cheminFichier;

    /** Le fichier depose : image, PDF ou document bureautique. */
    @Lob
    @Column(name = "contenu")
    private byte[] contenu;

    @Column(name = "contenu_content_type")
    private String contenuContentType;

    @Size(max = 100)
    @Column(name = "nature_piece", length = 100)
    private String naturePiece;

    /**
     * Taille du fichier en octets.
     *
     * <p>Conservee a part pour afficher une liste sans charger les contenus : un tableau de dix
     * pieces rapatrierait autrement plusieurs mega-octets pour n'en montrer que les noms.
     */
    @Column(name = "taille_fichier")
    private Long tailleFichier;

    @NotNull
    @Column(name = "date_ajout", nullable = false)
    private Instant dateAjout;

    @ManyToOne(optional = false)
    @NotNull
    @JsonIgnoreProperties(
        value = { "agent", "ayantDroit", "typeSoin", "etablissementSante", "gestionnaireCreateur", "assigneA" },
        allowSetters = true
    )
    private DemandePriseEnCharge demande;

    // jhipster-needle-entity-add-field - JHipster will add fields here

    public Long getId() {
        return this.id;
    }

    public PieceJustificative id(Long id) {
        this.setId(id);
        return this;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getNomFichier() {
        return this.nomFichier;
    }

    public PieceJustificative nomFichier(String nomFichier) {
        this.setNomFichier(nomFichier);
        return this;
    }

    public void setNomFichier(String nomFichier) {
        this.nomFichier = nomFichier;
    }

    public String getCheminFichier() {
        return this.cheminFichier;
    }

    public PieceJustificative cheminFichier(String cheminFichier) {
        this.setCheminFichier(cheminFichier);
        return this;
    }

    public void setCheminFichier(String cheminFichier) {
        this.cheminFichier = cheminFichier;
    }

    public String getNaturePiece() {
        return this.naturePiece;
    }

    public PieceJustificative naturePiece(String naturePiece) {
        this.setNaturePiece(naturePiece);
        return this;
    }

    public void setNaturePiece(String naturePiece) {
        this.naturePiece = naturePiece;
    }

    public Instant getDateAjout() {
        return this.dateAjout;
    }

    public PieceJustificative dateAjout(Instant dateAjout) {
        this.setDateAjout(dateAjout);
        return this;
    }

    public void setDateAjout(Instant dateAjout) {
        this.dateAjout = dateAjout;
    }

    public DemandePriseEnCharge getDemande() {
        return this.demande;
    }

    public void setDemande(DemandePriseEnCharge demandePriseEnCharge) {
        this.demande = demandePriseEnCharge;
    }

    public PieceJustificative demande(DemandePriseEnCharge demandePriseEnCharge) {
        this.setDemande(demandePriseEnCharge);
        return this;
    }

    public byte[] getContenu() {
        return this.contenu;
    }

    public void setContenu(byte[] contenu) {
        this.contenu = contenu;
    }

    public PieceJustificative contenu(byte[] contenu) {
        this.setContenu(contenu);
        return this;
    }

    public String getContenuContentType() {
        return this.contenuContentType;
    }

    public void setContenuContentType(String contenuContentType) {
        this.contenuContentType = contenuContentType;
    }

    public PieceJustificative contenuContentType(String contenuContentType) {
        this.setContenuContentType(contenuContentType);
        return this;
    }

    public Long getTailleFichier() {
        return this.tailleFichier;
    }

    public void setTailleFichier(Long tailleFichier) {
        this.tailleFichier = tailleFichier;
    }

    public PieceJustificative tailleFichier(Long tailleFichier) {
        this.setTailleFichier(tailleFichier);
        return this;
    }

    // jhipster-needle-entity-add-getters-setters - JHipster will add getters and setters here

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof PieceJustificative)) {
            return false;
        }
        return getId() != null && getId().equals(((PieceJustificative) o).getId());
    }

    @Override
    public int hashCode() {
        // see https://vladmihalcea.com/how-to-implement-equals-and-hashcode-using-the-jpa-entity-identifier/
        return getClass().hashCode();
    }

    // prettier-ignore
    @Override
    public String toString() {
        return "PieceJustificative{" +
            "id=" + getId() +
            ", nomFichier='" + getNomFichier() + "'" +
            ", cheminFichier='" + getCheminFichier() + "'" +
            ", dateAjout='" + getDateAjout() + "'" +
            "}";
    }
}
