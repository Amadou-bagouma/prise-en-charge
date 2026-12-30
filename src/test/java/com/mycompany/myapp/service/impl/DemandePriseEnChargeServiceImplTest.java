package com.mycompany.myapp.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mycompany.myapp.domain.DemandePriseEnCharge;
import com.mycompany.myapp.domain.User;
import com.mycompany.myapp.domain.enumeration.StatutDemande;
import com.mycompany.myapp.repository.AgentRepository;
import com.mycompany.myapp.repository.AyantDroitRepository;
import com.mycompany.myapp.repository.DemandePriseEnChargeRepository;
import com.mycompany.myapp.repository.HistoriqueActionRepository;
import com.mycompany.myapp.repository.NotificationRepository;
import com.mycompany.myapp.repository.TacheRepository;
import com.mycompany.myapp.repository.TypeSoinRepository;
import com.mycompany.myapp.repository.UserRepository;
import com.mycompany.myapp.service.AvisTempsReel;
import com.mycompany.myapp.service.ControleCompletudeDemande;
import com.mycompany.myapp.service.ExpirationDemande;
import com.mycompany.myapp.service.Parametres;
import com.mycompany.myapp.service.PerimetreAgent;
import com.mycompany.myapp.service.mapper.DemandePriseEnChargeMapper;
import com.mycompany.myapp.web.rest.errors.BadRequestAlertException;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/** Un dossier incomplet ne doit entrer dans le circuit ni a la soumission, ni a la resoumission. */
@ExtendWith(MockitoExtension.class)
class DemandePriseEnChargeServiceImplTest {

    @Mock
    private DemandePriseEnChargeRepository demandePriseEnChargeRepository;

    @Mock
    private DemandePriseEnChargeMapper demandePriseEnChargeMapper;

    @Mock
    private UserRepository userRepository;

    @Mock
    private HistoriqueActionRepository historiqueActionRepository;

    @Mock
    private TacheRepository tacheRepository;

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private TypeSoinRepository typeSoinRepository;

    @Mock
    private AgentRepository agentRepository;

    @Mock
    private AyantDroitRepository ayantDroitRepository;

    @Mock
    private ExpirationDemande expirationDemande;

    @Mock
    private AvisTempsReel avisTempsReel;

    @Mock
    private Parametres parametres;

    @Mock
    private ControleCompletudeDemande controleCompletudeDemande;

    @Mock
    private PerimetreAgent perimetreAgent;

    @InjectMocks
    private DemandePriseEnChargeServiceImpl service;

    private DemandePriseEnCharge demande;

    @BeforeEach
    void setUp() {
        User auteur = new User();
        auteur.setId(7L);
        auteur.setLogin("auteur");
        demande = new DemandePriseEnCharge();
        demande.setId(1L);
        demande.setGestionnaireCreateur(auteur);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("auteur", "n/a"));
        when(userRepository.findOneByLogin("auteur")).thenReturn(Optional.of(auteur));
        when(demandePriseEnChargeRepository.findById(1L)).thenReturn(Optional.of(demande));
        doThrow(new BadRequestAlertException("Dossier incomplet", "demandePriseEnCharge", "completude.incomplete"))
            .when(controleCompletudeDemande)
            .exigerCompletude(demande);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldNotSubmitAnIncompleteRequest() {
        demande.setStatut(StatutDemande.EN_SAISIE);

        assertThatThrownBy(() -> service.soumettre(1L)).isInstanceOf(BadRequestAlertException.class);

        assertThat(demande.getStatut()).isEqualTo(StatutDemande.EN_SAISIE);
        verify(demandePriseEnChargeRepository, never()).save(any());
    }

    @Test
    void shouldNotResubmitAnIncompleteRequest() {
        demande.setStatut(StatutDemande.RETOURNEE);

        assertThatThrownBy(() -> service.resoumettre(1L)).isInstanceOf(BadRequestAlertException.class);

        assertThat(demande.getStatut()).isEqualTo(StatutDemande.RETOURNEE);
        verify(demandePriseEnChargeRepository, never()).save(any());
    }
}
