package com.mycompany.myapp.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.mycompany.myapp.domain.enumeration.TypeBeneficiaire;
import com.mycompany.myapp.repository.AgentRepository;
import com.mycompany.myapp.repository.AyantDroitRepository;
import com.mycompany.myapp.repository.ComptePremieresCartes;
import com.mycompany.myapp.repository.TitulaireCarte;
import com.mycompany.myapp.service.dto.LotCartesDTO;
import com.mycompany.myapp.service.dto.PremieresCartesDTO;
import com.mycompany.myapp.web.rest.errors.BadRequestAlertException;
import java.util.List;
import java.util.stream.LongStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PremieresCartesServiceTest {

    @Mock
    private AgentRepository agentRepository;

    @Mock
    private AyantDroitRepository ayantDroitRepository;

    @Mock
    private CarteBeneficiaireService carteService;

    @Mock
    private ImpressionCartesService impressionCartesService;

    private PremieresCartesService service;

    @BeforeEach
    void preparer() {
        service = new PremieresCartesService(agentRepository, ayantDroitRepository, carteService, impressionCartesService);
        when(impressionCartesService.regionCiblee(any())).thenReturn(3L);
    }

    @Test
    void lApercuSepareCeQuiSeraEtabliDeCeQuiAttendUneVerification() {
        List<ComptePremieresCartes> agents = List.of(compte(true, true, 4), compte(true, false, 6), compte(false, false, 2));
        List<ComptePremieresCartes> ayantsDroit = List.of(compte(true, false, 5), compte(false, true, 1));
        when(agentRepository.compterSansCarte(3L)).thenReturn(agents);
        when(ayantDroitRepository.compterSansCarte(3L)).thenReturn(ayantsDroit);

        assertThat(service.apercu(null)).isEqualTo(new PremieresCartesDTO(10, 5, 11, 3));
    }

    @Test
    void unRefusNArretePasLesAutresCartes() {
        List<TitulaireCarte> agents = List.of(titulaire(1, "UN"), titulaire(2, "DEUX"));
        List<TitulaireCarte> ayantsDroit = List.of(titulaire(9, "ENFANT"));
        when(agentRepository.findFamillesSansPremiereCarte(3L, 0L, PageRequest.of(0, 25))).thenReturn(List.of(1L, 2L));
        when(agentRepository.findSansCarte(List.of(1L, 2L))).thenReturn(agents);
        when(ayantDroitRepository.findSansCarte(List.of(1L, 2L))).thenReturn(ayantsDroit);
        when(carteService.generer(TypeBeneficiaire.AGENT, 1L)).thenThrow(
            new BadRequestAlertException("Le droit de ce beneficiaire a pris fin", "carteBeneficiaire", "carte.droit.expire")
        );

        LotCartesDTO lot = service.etablir(null, null);

        assertThat(lot.traitees()).isEqualTo(2);
        assertThat(lot.refus()).containsExactly(new LotCartesDTO.Refus("M1", "UN", "P", "Le droit de ce beneficiaire a pris fin"));
        assertThat(lot.suivant()).isNull();
        InOrder ordre = inOrder(carteService);
        ordre.verify(carteService).generer(TypeBeneficiaire.AGENT, 2L);
        ordre.verify(carteService).generer(TypeBeneficiaire.AYANT_DROIT, 9L);
    }

    @Test
    void unLotPleinIndiqueOuReprendre() {
        List<Long> familles = LongStream.rangeClosed(1, PremieresCartesService.AGENTS_PAR_LOT).boxed().toList();
        when(agentRepository.findFamillesSansPremiereCarte(anyLong(), anyLong(), any())).thenReturn(familles);

        assertThat(service.etablir(3L, 0L).suivant()).isEqualTo(PremieresCartesService.AGENTS_PAR_LOT);
    }

    @Test
    void uneAutreRegionEstRefuseeAvantToutTravail() {
        when(impressionCartesService.regionCiblee(4L)).thenThrow(new AccessDeniedException("Cette region n'est pas la votre"));

        assertThatThrownBy(() -> service.etablir(4L, 0L)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.apercu(4L)).isInstanceOf(AccessDeniedException.class);
        verify(impressionCartesService, times(2)).regionCiblee(4L);
        verifyNoInteractions(agentRepository, ayantDroitRepository, carteService);
    }

    private static ComptePremieresCartes compte(boolean valide, boolean avecPhoto, long nombre) {
        ComptePremieresCartes compte = mock(ComptePremieresCartes.class);
        when(compte.getValide()).thenReturn(valide);
        when(compte.getAvecPhoto()).thenReturn(avecPhoto);
        when(compte.getNombre()).thenReturn(nombre);
        return compte;
    }

    private static TitulaireCarte titulaire(long id, String nom) {
        TitulaireCarte titulaire = mock(TitulaireCarte.class);
        when(titulaire.getId()).thenReturn(id);
        when(titulaire.getMatricule()).thenReturn("M" + id);
        when(titulaire.getNom()).thenReturn(nom);
        when(titulaire.getPrenom()).thenReturn("P");
        return titulaire;
    }
}
