package com.mycompany.myapp.service;

import static com.mycompany.myapp.domain.enumeration.StatutValidationCarte.EN_ATTENTE_VALIDATION_DRH_1;
import static com.mycompany.myapp.domain.enumeration.StatutValidationCarte.EN_ATTENTE_VALIDATION_DRH_2;
import static com.mycompany.myapp.domain.enumeration.StatutValidationCarte.VALIDEE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.mycompany.myapp.repository.CarteBeneficiaireRepository;
import com.mycompany.myapp.repository.CartesAViser;
import com.mycompany.myapp.repository.TitulaireCarte;
import com.mycompany.myapp.security.ActionsConstants;
import com.mycompany.myapp.service.dto.CartesAViserDTO;
import com.mycompany.myapp.service.dto.LotCartesDTO;
import com.mycompany.myapp.web.rest.errors.BadRequestAlertException;
import java.util.List;
import java.util.stream.LongStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class VisasCartesServiceTest {

    @Mock
    private CarteBeneficiaireRepository carteRepository;

    @Mock
    private CarteBeneficiaireService carteService;

    @Mock
    private ImpressionCartesService impressionCartesService;

    private VisasCartesService service;

    @BeforeEach
    void preparer() {
        service = new VisasCartesService(carteRepository, carteService, impressionCartesService);
        when(impressionCartesService.regionCiblee(any())).thenReturn(3L);
        connecter(ActionsConstants.CARTE_VALIDER_DRH_1);
    }

    @AfterEach
    void deconnecter() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void chacunNeVoitQueLeVisaDeSonRessort() {
        CartesAViser premier = aViser();
        when(carteRepository.compterAViser(eq(3L), any())).thenReturn(List.of(premier));

        assertThat(service.apercu(null)).containsExactly(new CartesAViserDTO(EN_ATTENTE_VALIDATION_DRH_1, 8, 2, 40L));
        connecter(ActionsConstants.CARTE_VALIDER_DRH_2);
        assertThat(service.apercu(null)).containsExactly(new CartesAViserDTO(EN_ATTENTE_VALIDATION_DRH_2, 0, 0, null));
    }

    @Test
    void leVisaDUneAutreEtapeEstRefuseAvantToutTravail() {
        assertThatThrownBy(() -> service.viser(3L, EN_ATTENTE_VALIDATION_DRH_2, 40L, 0L)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.viser(3L, VALIDEE, 40L, 0L)).isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(carteRepository, carteService);
    }

    @Test
    void unRefusNArretePasLesAutresVisas() {
        List<TitulaireCarte> cartes = List.of(carte(1), carte(2));
        when(carteRepository.findAViser(eq(3L), eq(EN_ATTENTE_VALIDATION_DRH_1), any(), eq(0L), eq(40L), any())).thenReturn(cartes);
        when(carteService.valider(1L, EN_ATTENTE_VALIDATION_DRH_1)).thenThrow(
            new BadRequestAlertException("L'agent ne dispose pas d'un droit actif", "finDroit", "carte.agent.non.couvert")
        );

        LotCartesDTO lot = service.viser(null, EN_ATTENTE_VALIDATION_DRH_1, 40L, 0L);

        assertThat(lot.traitees()).isEqualTo(1);
        assertThat(lot.refus()).containsExactly(new LotCartesDTO.Refus("M1", "N1", "P", "L'agent ne dispose pas d'un droit actif"));
        assertThat(lot.suivant()).isNull();
        verify(carteService).valider(2L, EN_ATTENTE_VALIDATION_DRH_1);
    }

    @Test
    void unLotPleinIndiqueOuReprendre() {
        List<TitulaireCarte> cartes = LongStream.rangeClosed(1, VisasCartesService.CARTES_PAR_LOT)
            .mapToObj(VisasCartesServiceTest::carte)
            .toList();
        when(carteRepository.findAViser(any(), any(), any(), any(), any(), any())).thenReturn(cartes);

        assertThat(service.viser(3L, EN_ATTENTE_VALIDATION_DRH_1, 400L, 0L).suivant()).isEqualTo(VisasCartesService.CARTES_PAR_LOT);
    }

    private static void connecter(String droit) {
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken("drh", "x", AuthorityUtils.createAuthorityList(droit))
        );
    }

    private static CartesAViser aViser() {
        CartesAViser cartes = mock(CartesAViser.class);
        when(cartes.getEtape()).thenReturn(EN_ATTENTE_VALIDATION_DRH_1);
        when(cartes.getNombre()).thenReturn(8L);
        when(cartes.getSansPhoto()).thenReturn(2L);
        when(cartes.getDerniere()).thenReturn(40L);
        return cartes;
    }

    private static TitulaireCarte carte(long id) {
        TitulaireCarte carte = mock(TitulaireCarte.class);
        when(carte.getId()).thenReturn(id);
        when(carte.getMatricule()).thenReturn("M" + id);
        when(carte.getNom()).thenReturn("N" + id);
        when(carte.getPrenom()).thenReturn("P");
        return carte;
    }
}
