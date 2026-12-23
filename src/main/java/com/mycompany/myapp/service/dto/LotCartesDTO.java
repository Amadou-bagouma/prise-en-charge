package com.mycompany.myapp.service.dto;

import com.mycompany.myapp.repository.TitulaireCarte;
import com.mycompany.myapp.web.rest.errors.BadRequestAlertException;
import java.io.Serializable;
import java.util.List;

/**
 * Le resultat d'un lot de cartes etablies ou visees.
 *
 * @param traitees le nombre de cartes etablies ou visees.
 * @param refus les titulaires dont la carte a ete refusee, et pourquoi.
 * @param suivant ou reprendre, ou {@code null} quand la region est terminee.
 */
public record LotCartesDTO(int traitees, List<Refus> refus, Long suivant) implements Serializable {
    public record Refus(String matricule, String nom, String prenom, String motif) implements Serializable {
        public static Refus de(TitulaireCarte titulaire, BadRequestAlertException refusee) {
            return new Refus(titulaire.getMatricule(), titulaire.getNom(), titulaire.getPrenom(), refusee.getBody().getTitle());
        }
    }
}
