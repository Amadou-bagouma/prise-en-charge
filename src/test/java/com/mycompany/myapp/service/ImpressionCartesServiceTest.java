package com.mycompany.myapp.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.mycompany.myapp.domain.Agent;
import com.mycompany.myapp.domain.AyantDroit;
import com.mycompany.myapp.domain.CarteBeneficiaire;
import com.mycompany.myapp.repository.CarteBeneficiaireRepository;
import com.mycompany.myapp.service.dto.CarteImpressionDTO;
import com.mycompany.myapp.web.rest.errors.BadRequestAlertException;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ImpressionCartesServiceTest {

    @Mock
    private CarteBeneficiaireRepository carteRepository;

    @Mock
    private PerimetreAgent perimetreAgent;

    private ImpressionCartesService service;

    @BeforeEach
    void preparer() {
        service = new ImpressionCartesService(carteRepository, perimetreAgent);
        when(perimetreAgent.regionDuCompteCourant()).thenReturn(Optional.empty());
        when(carteRepository.findImprimablesDeLaRegion(any(), any(), any())).thenReturn(new PageImpl<>(List.of()));
    }

    @Test
    void unCompteRegionalNImprimeQueSaRegion() {
        when(perimetreAgent.regionDuCompteCourant()).thenReturn(Optional.of(3L));

        service.cartesDeLaRegion(null, 0, 20);

        verify(carteRepository).findImprimablesDeLaRegion(eq(3L), any(), eq(PageRequest.of(0, 20)));
        assertThatThrownBy(() -> service.cartesDeLaRegion(4L, 0, 20)).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void lAdministrationDoitDesignerUneRegion() {
        assertThatThrownBy(() -> service.cartesDeLaRegion(null, 0, 20)).isInstanceOf(BadRequestAlertException.class);
        service.cartesDeLaRegion(4L, 0, 5000);

        verify(carteRepository).findImprimablesDeLaRegion(eq(4L), any(), eq(PageRequest.of(0, ImpressionCartesService.TAILLE_LOT_MAX)));
    }

    @Test
    void unCompteDAgentEstRefuse() {
        when(perimetreAgent.estBorne()).thenReturn(true);

        assertThatThrownBy(() -> service.cartesDeLaRegion(4L, 0, 20)).isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(carteRepository);
    }

    @Test
    void laCarteDUnAyantDroitPorteSonIdentiteEtLeTelephoneDeLAgent() {
        Agent agent = new Agent();
        agent.setNom("SOULEY");
        agent.setTelephone("90000000");
        AyantDroit enfant = new AyantDroit();
        enfant.setNom("MOUSSA");
        CarteBeneficiaire carteAgent = new CarteBeneficiaire();
        carteAgent.setAgent(agent);
        CarteBeneficiaire carteEnfant = new CarteBeneficiaire();
        carteEnfant.setAgent(agent);
        carteEnfant.setAyantDroit(enfant);
        when(carteRepository.findImprimablesDeLaRegion(any(), any(), any())).thenReturn(new PageImpl<>(List.of(carteAgent, carteEnfant)));

        List<CarteImpressionDTO> cartes = service.cartesDeLaRegion(4L, 0, 20).getContent();

        assertThat(cartes).extracting(CarteImpressionDTO::nom).containsExactly("SOULEY", "MOUSSA");
        assertThat(cartes).extracting(CarteImpressionDTO::telephone).containsOnly("90000000");
    }
}
