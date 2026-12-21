package com.mycompany.myapp.service.dto;

import jakarta.validation.constraints.*;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * A DTO for the {@link com.mycompany.myapp.domain.TypeSoin} entity.
 */
@SuppressWarnings("common-java:DuplicatedBlocks")
public class TypeSoinDTO implements Serializable {

    private Long id;

    @NotNull
    @Size(max = 50)
    @Pattern(regexp = "^[A-Z][A-Z0-9_]*$", message = "Le code doit etre en majuscules, sans espace ni accent.")
    private String code;

    @NotNull
    @Size(max = 100)
    private String libelle;

    @Size(max = 500)
    private String description;

    @NotNull
    private Integer ordre = 0;

    @NotNull
    private Boolean actif = true;

    @Size(max = 30)
    private List<@NotBlank @Size(max = 100) String> piecesRequises;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getLibelle() {
        return libelle;
    }

    public void setLibelle(String libelle) {
        this.libelle = libelle;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Integer getOrdre() {
        return ordre;
    }

    public void setOrdre(Integer ordre) {
        this.ordre = ordre;
    }

    public Boolean getActif() {
        return actif;
    }

    public void setActif(Boolean actif) {
        this.actif = actif;
    }

    public List<String> getPiecesRequises() {
        return piecesRequises;
    }

    public void setPiecesRequises(List<String> piecesRequises) {
        this.piecesRequises = piecesRequises == null ? null : new ArrayList<>(piecesRequises);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof TypeSoinDTO)) {
            return false;
        }

        TypeSoinDTO typeSoinDTO = (TypeSoinDTO) o;
        if (this.id == null) {
            return false;
        }
        return Objects.equals(this.id, typeSoinDTO.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.id);
    }

    // prettier-ignore
    @Override
    public String toString() {
        return "TypeSoinDTO{" +
            "id=" + getId() +
            ", code='" + getCode() + "'" +
            ", libelle='" + getLibelle() + "'" +
            ", description='" + getDescription() + "'" +
            ", ordre=" + getOrdre() +
            ", actif='" + getActif() + "'" +
            ", piecesRequises=" + getPiecesRequises() +
            "}";
    }
}
