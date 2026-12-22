package com.mycompany.myapp.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.mycompany.myapp.domain.Agent;
import com.mycompany.myapp.domain.DemandePriseEnCharge;
import com.mycompany.myapp.domain.EtablissementSante;
import com.mycompany.myapp.domain.TypeSoin;
import com.mycompany.myapp.domain.enumeration.TypeBeneficiaire;
import com.mycompany.myapp.repository.PieceJustificativeRepository;
import com.mycompany.myapp.web.rest.errors.BadRequestAlertException;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ControleCompletudeDemandeTest {

    @Mock
    private PieceJustificativeRepository pieceJustificativeRepository;

    @InjectMocks
    private ControleCompletudeDemande controleCompletudeDemande;

    @Test
    void shouldListEveryMissingElement() {
        DemandePriseEnCharge demande = new DemandePriseEnCharge();
        demande.setId(42L);
        demande.setTypeBeneficiaire(TypeBeneficiaire.AGENT);
        when(pieceJustificativeRepository.existsByDemande_IdAndContenuIsNotNull(42L)).thenReturn(false);

        assertThat(controleCompletudeDemande.elementsManquants(demande)).containsExactly(
            "bénéficiaire",
            "type de soins",
            "établissement de santé",
            "pièce justificative"
        );
    }

    @Test
    void shouldAcceptACompleteRequestWithAnUploadedFile() {
        DemandePriseEnCharge demande = new DemandePriseEnCharge();
        demande.setId(42L);
        demande.setTypeBeneficiaire(TypeBeneficiaire.AGENT);
        demande.setAgent(new Agent().id(5L));
        demande.setTypeSoins(Set.of(new TypeSoin()));
        demande.setEtablissementSante(new EtablissementSante().id(7L));
        when(pieceJustificativeRepository.existsByDemande_IdAndContenuIsNotNull(42L)).thenReturn(true);

        assertThat(controleCompletudeDemande.elementsManquants(demande)).isEmpty();
    }

    @Test
    void shouldRequireEachConfiguredDocumentAndRecognizeItsCategory() {
        DemandePriseEnCharge demande = new DemandePriseEnCharge();
        demande.setId(42L);
        demande.setTypeBeneficiaire(TypeBeneficiaire.AGENT);
        demande.setTypeSoins(Set.of(new TypeSoin().piecesRequises(List.of("Ordonnance", "Résultats d'examens"))));
        when(pieceJustificativeRepository.findNaturesByDemandeIdAndContenuIsNotNull(42L)).thenReturn(List.of("Ordonnance"));

        assertThat(controleCompletudeDemande.elementsManquants(demande)).contains("pièce requise : Résultats d'examens");
    }

    @Test
    void shouldRequireTheBeneficiaryMatchingTheSelectedType() {
        DemandePriseEnCharge demande = new DemandePriseEnCharge();
        demande.setId(42L);
        demande.setTypeBeneficiaire(TypeBeneficiaire.AYANT_DROIT);
        demande.setAgent(new Agent().id(5L));
        when(pieceJustificativeRepository.existsByDemande_IdAndContenuIsNotNull(42L)).thenReturn(true);

        assertThat(controleCompletudeDemande.elementsManquants(demande)).contains("bénéficiaire");
    }

    @Test
    void shouldRejectAnIncompleteRequestWithAUsefulErrorCode() {
        DemandePriseEnCharge demande = new DemandePriseEnCharge();
        demande.setId(42L);
        demande.setTypeBeneficiaire(TypeBeneficiaire.AGENT);
        when(pieceJustificativeRepository.existsByDemande_IdAndContenuIsNotNull(42L)).thenReturn(false);

        assertThatThrownBy(() -> controleCompletudeDemande.exigerCompletude(demande))
            .isInstanceOf(BadRequestAlertException.class)
            .hasMessageContaining("bénéficiaire")
            .hasMessageContaining("pièce justificative")
            .satisfies(refus ->
                assertThat(((BadRequestAlertException) refus).getBody().getProperties()).containsEntry(
                    "elementsManquants",
                    List.of("bénéficiaire", "type de soins", "établissement de santé", "pièce justificative")
                )
            );
    }
}
