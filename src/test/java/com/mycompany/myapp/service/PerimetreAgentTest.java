package com.mycompany.myapp.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.mycompany.myapp.domain.Region;
import com.mycompany.myapp.domain.User;
import com.mycompany.myapp.repository.AgentRepository;
import com.mycompany.myapp.repository.UserRepository;
import com.mycompany.myapp.security.ActionsConstants;
import com.mycompany.myapp.security.AuthoritiesConstants;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

@ExtendWith(MockitoExtension.class)
class PerimetreAgentTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private AgentRepository agentRepository;

    @InjectMocks
    private PerimetreAgent perimetreAgent;

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldKeepAReferenceDataManagerWithinItsRegion() {
        connecter(ActionsConstants.REFERENTIEL_MODIFIER);
        Region niamey = new Region();
        niamey.setId(1L);
        User compte = new User();
        compte.setRegion(niamey);
        when(userRepository.findOneWithAuthoritiesByLogin("awa")).thenReturn(Optional.of(compte));

        assertThatCode(() -> perimetreAgent.exigerRegionDuCompte(1L)).doesNotThrowAnyException();
        assertThatThrownBy(() -> perimetreAgent.exigerRegionDuCompte(2L)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> perimetreAgent.exigerRegionDuCompte(null)).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void shouldLetAnAdministratorActOnEveryRegion() {
        connecter(AuthoritiesConstants.ADMIN);

        assertThatCode(() -> perimetreAgent.exigerRegionDuCompte(2L)).doesNotThrowAnyException();
    }

    @Test
    void leSecretaireMedicalVoitToutAgentMaisNeSortPasDeSaRegionPourLeReste() {
        connecter(ActionsConstants.DEMANDE_TOUS_AGENTS);
        Region niamey = new Region();
        niamey.setId(1L);
        User compte = new User();
        compte.setRegion(niamey);
        when(userRepository.findOneWithAuthoritiesByLogin("awa")).thenReturn(Optional.of(compte));

        assertThat(perimetreAgent.filtreRegionBeneficiaires()).isEmpty();
        assertThatCode(() -> perimetreAgent.exigerBeneficiaireVisible(99L)).doesNotThrowAnyException();

        assertThat(perimetreAgent.regionDesEtablissements()).contains(1L);
        assertThat(perimetreAgent.filtreRegion().orElseThrow().getEquals()).isEqualTo(1L);
        assertThat(perimetreAgent.regionDuNouveauDossier(99L).map(Region::getId)).contains(1L);
        assertThatThrownBy(() -> perimetreAgent.exigerDansLaRegion(99L)).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void sansLeDroitSurTousLesAgentsOnNeVoitQueCeuxDeSaRegion() {
        connecter(ActionsConstants.DEMANDE_CREER);
        Region niamey = new Region();
        niamey.setId(1L);
        User compte = new User();
        compte.setRegion(niamey);
        when(userRepository.findOneWithAuthoritiesByLogin("awa")).thenReturn(Optional.of(compte));

        assertThat(perimetreAgent.filtreRegionBeneficiaires().orElseThrow().getEquals()).isEqualTo(1L);
        assertThatThrownBy(() -> perimetreAgent.exigerBeneficiaireVisible(99L)).isInstanceOf(AccessDeniedException.class);
    }

    private static void connecter(String droit) {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("awa", "n/a", droit));
    }
}
