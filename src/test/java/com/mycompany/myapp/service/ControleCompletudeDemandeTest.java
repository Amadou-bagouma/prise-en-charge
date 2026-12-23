package com.mycompany.myapp.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mycompany.myapp.domain.Agent;
import com.mycompany.myapp.domain.DemandePriseEnCharge;
import com.mycompany.myapp.domain.EtablissementSante;
import com.mycompany.myapp.domain.TypeSoin;
import com.mycompany.myapp.domain.enumeration.TypeBeneficiaire;
import com.mycompany.myapp.web.rest.errors.BadRequestAlertException;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ControleCompletudeDemandeTest {

    private final ControleCompletudeDemande controleCompletudeDemande = new ControleCompletudeDemande();

    @Test
    void shouldListEveryMissingElement() {
        DemandePriseEnCharge demande = new DemandePriseEnCharge();
        demande.setId(42L);
        demande.setTypeBeneficiaire(TypeBeneficiaire.AGENT);

        assertThat(controleCompletudeDemande.elementsManquants(demande)).containsExactly(
            "bénéficiaire",
            "type de soins",
            "établissement de santé"
        );
    }

    @Test
    void shouldAcceptACompleteRequestWithoutAnyDocument() {
        DemandePriseEnCharge demande = new DemandePriseEnCharge();
        demande.setId(42L);
        demande.setTypeBeneficiaire(TypeBeneficiaire.AGENT);
        demande.setAgent(new Agent().id(5L));
        demande.setTypeSoins(Set.of(new TypeSoin().piecesRequises(List.of("Ordonnance"))));
        demande.setEtablissementSante(new EtablissementSante().id(7L));

        assertThat(controleCompletudeDemande.elementsManquants(demande)).isEmpty();
    }

    @Test
    void shouldRequireTheBeneficiaryMatchingTheSelectedType() {
        DemandePriseEnCharge demande = new DemandePriseEnCharge();
        demande.setId(42L);
        demande.setTypeBeneficiaire(TypeBeneficiaire.AYANT_DROIT);
        demande.setAgent(new Agent().id(5L));

        assertThat(controleCompletudeDemande.elementsManquants(demande)).contains("bénéficiaire");
    }

    @Test
    void shouldRejectAnIncompleteRequestWithAUsefulErrorCode() {
        DemandePriseEnCharge demande = new DemandePriseEnCharge();
        demande.setId(42L);
        demande.setTypeBeneficiaire(TypeBeneficiaire.AGENT);

        assertThatThrownBy(() -> controleCompletudeDemande.exigerCompletude(demande))
            .isInstanceOf(BadRequestAlertException.class)
            .hasMessageContaining("bénéficiaire")
            .satisfies(refus ->
                assertThat(((BadRequestAlertException) refus).getBody().getProperties()).containsEntry(
                    "elementsManquants",
                    List.of("bénéficiaire", "type de soins", "établissement de santé")
                )
            );
    }
}
