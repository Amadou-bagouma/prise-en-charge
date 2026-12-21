package com.mycompany.myapp.service.dto;

import jakarta.validation.constraints.*;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;

/**
 * A DTO for the {@link com.mycompany.myapp.domain.PieceJustificative} entity.
 */
@SuppressWarnings("common-java:DuplicatedBlocks")
public class PieceJustificativeDTO implements Serializable {

    private Long id;

    @NotNull
    private String nomFichier;

    private String cheminFichier;

    @Size(max = 100)
    private String naturePiece;

    /** Le fichier deposé. Absent des listes : seule la consultation d'une pièce le rapatrie. */
    private byte[] contenu;

    private String contenuContentType;

    private Long tailleFichier;

    @NotNull
    private Instant dateAjout;

    @NotNull
    private DemandePriseEnChargeDTO demande;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getNomFichier() {
        return nomFichier;
    }

    public void setNomFichier(String nomFichier) {
        this.nomFichier = nomFichier;
    }

    public String getCheminFichier() {
        return cheminFichier;
    }

    public void setCheminFichier(String cheminFichier) {
        this.cheminFichier = cheminFichier;
    }

    public String getNaturePiece() {
        return naturePiece;
    }

    public void setNaturePiece(String naturePiece) {
        this.naturePiece = naturePiece;
    }

    public Instant getDateAjout() {
        return dateAjout;
    }

    public void setDateAjout(Instant dateAjout) {
        this.dateAjout = dateAjout;
    }

    public DemandePriseEnChargeDTO getDemande() {
        return demande;
    }

    public void setDemande(DemandePriseEnChargeDTO demande) {
        this.demande = demande;
    }

    public byte[] getContenu() {
        return contenu;
    }

    public void setContenu(byte[] contenu) {
        this.contenu = contenu;
    }

    public String getContenuContentType() {
        return contenuContentType;
    }

    public void setContenuContentType(String contenuContentType) {
        this.contenuContentType = contenuContentType;
    }

    public Long getTailleFichier() {
        return tailleFichier;
    }

    public void setTailleFichier(Long tailleFichier) {
        this.tailleFichier = tailleFichier;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof PieceJustificativeDTO)) {
            return false;
        }

        PieceJustificativeDTO pieceJustificativeDTO = (PieceJustificativeDTO) o;
        if (this.id == null) {
            return false;
        }
        return Objects.equals(this.id, pieceJustificativeDTO.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.id);
    }

    // prettier-ignore
    @Override
    public String toString() {
        return "PieceJustificativeDTO{" +
            "id=" + getId() +
            ", nomFichier='" + getNomFichier() + "'" +
            ", cheminFichier='" + getCheminFichier() + "'" +
            ", naturePiece='" + getNaturePiece() + "'" +
            ", dateAjout='" + getDateAjout() + "'" +
            ", demande=" + getDemande() +
            "}";
    }
}
