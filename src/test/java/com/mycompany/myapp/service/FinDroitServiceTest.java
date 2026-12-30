package com.mycompany.myapp.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mycompany.myapp.domain.Agent;
import com.mycompany.myapp.domain.AyantDroit;
import com.mycompany.myapp.domain.CarteBeneficiaire;
import com.mycompany.myapp.domain.FinDroit;
import com.mycompany.myapp.domain.enumeration.EtatFinDroit;
import com.mycompany.myapp.domain.enumeration.LienParente;
import com.mycompany.myapp.domain.enumeration.StatutAgent;
import com.mycompany.myapp.domain.enumeration.StatutAyantDroit;
import com.mycompany.myapp.domain.enumeration.StatutValidationAgent;
import com.mycompany.myapp.domain.enumeration.TypeFinDroit;
import com.mycompany.myapp.repository.AgentRepository;
import com.mycompany.myapp.repository.AyantDroitRepository;
import com.mycompany.myapp.repository.CarteBeneficiaireRepository;
import com.mycompany.myapp.repository.FinDroitRepository;
import com.mycompany.myapp.service.dto.DecisionFinDroitDTO;
import com.mycompany.myapp.service.dto.FinDroitDTO;
import com.mycompany.myapp.web.rest.errors.BadRequestAlertException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class FinDroitServiceTest {

    @Mock
    private FinDroitRepository finDroitRepository;

    @Mock
    private AgentRepository agentRepository;

    @Mock
    private AyantDroitRepository ayantDroitRepository;

    @Mock
    private CarteBeneficiaireRepository carteRepository;

    @Mock
    private AgentService agentService;

    @Mock
    private AyantDroitService ayantDroitService;

    @Mock
    private Parametres parametres;

    @Mock
    private JournalActions journal;

    private FinDroitService service;

    private Agent agent;

    private final LocalDate aujourdhui = LocalDate.now();

    @BeforeEach
    void preparer() {
        service = new FinDroitService(
            finDroitRepository,
            agentRepository,
            ayantDroitRepository,
            carteRepository,
            agentService,
            ayantDroitService,
            parametres,
            journal
        );
        agent = new Agent();
        agent.setId(1L);
        agent.setMatricule("1737");
        agent.setStatut(StatutAgent.ACTIF);
        agent.setStatutValidation(StatutValidationAgent.VALIDE);
        when(agentRepository.findById(1L)).thenReturn(Optional.of(agent));
        when(finDroitRepository.save(any(FinDroit.class))).thenAnswer(i -> i.getArgument(0));
        when(parametres.entier(eq(Parametres.AGE_LIMITE_ENFANT), anyInt())).thenReturn(21);
        when(parametres.entier(eq(Parametres.AGE_RETRAITE_AGENT), anyInt())).thenReturn(60);
    }

    @Test
    void uneCarteNePeutPasEtreEtabliePourUnAgentNonValide() {
        agent.setStatutValidation(StatutValidationAgent.EN_SAISIE);

        assertThatThrownBy(() -> service.exigerDroitActifPourCarte(agent, null))
            .isInstanceOf(BadRequestAlertException.class)
            .hasMessageContaining("n'a pas encore ete valide");
    }

    @Test
    void uneDateFutureProgrammeSansToucherAuStatut() {
        FinDroitDTO resultat = service.deciderPourAgent(
            1L,
            new DecisionFinDroitDTO(TypeFinDroit.DEPART_RETRAITE, aujourdhui.plusMonths(6), "ARR-12", null)
        );

        assertThat(resultat.etat()).isEqualTo(EtatFinDroit.PROGRAMMEE);
        verify(agentService, never()).changerStatut(anyLong(), anyString(), anyString());
    }

    @Test
    void uneDateAtteinteAppliqueEtAbregeLesCartes() {
        CarteBeneficiaire carte = new CarteBeneficiaire();
        carte.setDateDebutValidite(aujourdhui.minusYears(1));
        carte.setDateFinValidite(aujourdhui.plusYears(2));
        when(carteRepository.findByAgentIdOrderByDateFinValiditeDesc(1L)).thenReturn(List.of(carte));

        FinDroitDTO resultat = service.deciderPourAgent(1L, new DecisionFinDroitDTO(TypeFinDroit.LICENCIEMENT, aujourdhui, "DEC-9", null));

        assertThat(resultat.etat()).isEqualTo(EtatFinDroit.APPLIQUEE);
        verify(agentService).changerStatut(eq(1L), eq("RADIE"), anyString());
        assertThat(carte.getDateFinValidite()).isEqualTo(aujourdhui);
    }

    @Test
    void laDisponibiliteSuspendSansAbregerLesCartes() {
        service.deciderPourAgent(1L, new DecisionFinDroitDTO(TypeFinDroit.DISPONIBILITE, aujourdhui, null, null));

        verify(agentService).changerStatut(eq(1L), eq("SUSPENDU"), anyString());
        verify(carteRepository, never()).findByAgentIdOrderByDateFinValiditeDesc(anyLong());
    }

    @Test
    void leDetachementSuspendSansAbregerLesCartes() {
        service.deciderPourAgent(1L, new DecisionFinDroitDTO(TypeFinDroit.DETACHEMENT, aujourdhui, "DET-1", null));

        verify(agentService).changerStatut(eq(1L), eq("SUSPENDU"), anyString());
        verify(carteRepository, never()).findByAgentIdOrderByDateFinValiditeDesc(anyLong());
    }

    @Test
    void unAgentDejaSuspenduNePeutPasEtreDetache() {
        agent.setStatut(StatutAgent.SUSPENDU);

        assertThatThrownBy(() ->
            service.deciderPourAgent(1L, new DecisionFinDroitDTO(TypeFinDroit.DETACHEMENT, aujourdhui, null, null))
        ).isInstanceOf(BadRequestAlertException.class);
    }

    @Test
    void laDecisionDeReintegrationSeGardeAPartDeLObservation() {
        agent.setStatut(StatutAgent.SUSPENDU);
        FinDroit detachement = finDroit(TypeFinDroit.DETACHEMENT, EtatFinDroit.APPLIQUEE);
        when(finDroitRepository.findDeLAgent(1L, EtatFinDroit.APPLIQUEE)).thenReturn(List.of(detachement));

        FinDroitDTO resultat = service.reintegrerAgent(1L, " DEC-2026-45 ", "Fin de détachement");

        assertThat(resultat.decisionReintegration()).isEqualTo("DEC-2026-45");
        assertThat(resultat.motifCloture()).isEqualTo("Réintégration — Fin de détachement");
    }

    @Test
    void laReintegrationMetFinAuDetachement() {
        agent.setStatut(StatutAgent.SUSPENDU);
        FinDroit detachement = finDroit(TypeFinDroit.DETACHEMENT, EtatFinDroit.APPLIQUEE);
        when(finDroitRepository.findDeLAgent(1L, EtatFinDroit.APPLIQUEE)).thenReturn(List.of(detachement));

        service.reintegrerAgent(1L, null, "Fin de détachement");

        verify(agentService).changerStatut(eq(1L), eq("ACTIF"), anyString());
        assertThat(detachement.getEtat()).isEqualTo(EtatFinDroit.LEVEE);
    }

    @Test
    void unTypeReserveAuxAyantsDroitEstRefusePourUnAgent() {
        assertThatThrownBy(() ->
            service.deciderPourAgent(1L, new DecisionFinDroitDTO(TypeFinDroit.DIVORCE, aujourdhui, null, null))
        ).isInstanceOf(BadRequestAlertException.class);
    }

    @Test
    void autreCauseExigeUneObservation() {
        assertThatThrownBy(() ->
            service.deciderPourAgent(1L, new DecisionFinDroitDTO(TypeFinDroit.AUTRE, aujourdhui, null, " "))
        ).isInstanceOf(BadRequestAlertException.class);
    }

    @Test
    void uneSecondeFinDroitProgrammeeEstRefusee() {
        when(finDroitRepository.findDeLAgent(1L, EtatFinDroit.PROGRAMMEE)).thenReturn(List.of(new FinDroit()));

        assertThatThrownBy(() ->
            service.deciderPourAgent(1L, new DecisionFinDroitDTO(TypeFinDroit.DEPART_RETRAITE, aujourdhui.plusDays(10), null, null))
        ).isInstanceOf(BadRequestAlertException.class);
    }

    @Test
    void unAgentEnDisponibilitePeutEtreLicencieEtLaDisponibiliteEstLevee() {
        agent.setStatut(StatutAgent.SUSPENDU);
        FinDroit disponibilite = finDroit(TypeFinDroit.DISPONIBILITE, EtatFinDroit.APPLIQUEE);
        when(finDroitRepository.findDeLAgent(1L, EtatFinDroit.APPLIQUEE)).thenReturn(List.of(disponibilite));

        service.deciderPourAgent(1L, new DecisionFinDroitDTO(TypeFinDroit.LICENCIEMENT, aujourdhui, null, null));

        assertThat(disponibilite.getEtat()).isEqualTo(EtatFinDroit.LEVEE);
        verify(agentService).changerStatut(eq(1L), eq("RADIE"), anyString());
    }

    @Test
    void laReintegrationRendLeDroitEtLeveLaFinDeDroit() {
        agent.setStatut(StatutAgent.SUSPENDU);
        FinDroit disponibilite = finDroit(TypeFinDroit.DISPONIBILITE, EtatFinDroit.APPLIQUEE);
        when(finDroitRepository.findDeLAgent(1L, EtatFinDroit.APPLIQUEE)).thenReturn(List.of(disponibilite));

        service.reintegrerAgent(1L, null, "Fin de disponibilité");

        verify(agentService).changerStatut(eq(1L), eq("ACTIF"), anyString());
        assertThat(disponibilite.getEtat()).isEqualTo(EtatFinDroit.LEVEE);
    }

    @ParameterizedTest
    @EnumSource(
        value = TypeFinDroit.class,
        names = { "LICENCIEMENT", "REVOCATION", "DEMISSION", "FIN_CONTRAT", "AUTRE", "DEPART_RETRAITE", "DISPONIBILITE", "DETACHEMENT" }
    )
    void touteFinDeDroitAppliqueeSeLeveParUneReintegration(TypeFinDroit type) {
        agent.setStatut(type.getStatutAgent());
        agent.setDateNaissance(aujourdhui.minusYears(45));
        FinDroit enCours = finDroit(type, EtatFinDroit.APPLIQUEE);
        when(finDroitRepository.findDeLAgent(1L, EtatFinDroit.APPLIQUEE)).thenReturn(List.of(enCours));

        service.reintegrerAgent(1L, null, "Décision annulée");

        verify(agentService).changerStatut(eq(1L), eq("ACTIF"), anyString());
        assertThat(enCours.getEtat()).isEqualTo(EtatFinDroit.LEVEE);
    }

    @Test
    void unAgentDejaActifVoitSaFinDeDroitResteeOuverteLevee() {
        agent.setStatut(StatutAgent.ACTIF);
        FinDroit oubliee = finDroit(TypeFinDroit.DISPONIBILITE, EtatFinDroit.APPLIQUEE);
        when(finDroitRepository.findDeLAgent(1L, EtatFinDroit.APPLIQUEE)).thenReturn(List.of(oubliee));

        service.reintegrerAgent(1L, null, null);

        assertThat(oubliee.getEtat()).isEqualTo(EtatFinDroit.LEVEE);
    }

    @ParameterizedTest
    @EnumSource(value = StatutAgent.class, names = { "ACTIF", "SUSPENDU", "RADIE" })
    void sansFinDeDroitAppliqueeLaReintegrationEstRefusee(StatutAgent statut) {
        agent.setStatut(statut);
        when(finDroitRepository.findDeLAgent(1L, EtatFinDroit.APPLIQUEE)).thenReturn(List.of());

        assertThatThrownBy(() -> service.reintegrerAgent(1L, null, null)).isInstanceOf(BadRequestAlertException.class);
        verify(agentService, never()).changerStatut(anyLong(), anyString(), anyString());
    }

    @Test
    void unAgentDecedeNeSeReintegrePas() {
        agent.setStatut(StatutAgent.DECEDE);

        assertThatThrownBy(() -> service.reintegrerAgent(1L, null, null)).isInstanceOf(BadRequestAlertException.class);
    }

    @Test
    void seuleUneFinDroitProgrammeeSAnnule() {
        FinDroit appliquee = finDroit(TypeFinDroit.LICENCIEMENT, EtatFinDroit.APPLIQUEE);
        when(finDroitRepository.findOneById(5L)).thenReturn(Optional.of(appliquee));
        FinDroit programmee = finDroit(TypeFinDroit.DEPART_RETRAITE, EtatFinDroit.PROGRAMMEE);
        when(finDroitRepository.findOneById(6L)).thenReturn(Optional.of(programmee));

        assertThatThrownBy(() -> service.annuler(5L, null)).isInstanceOf(BadRequestAlertException.class);
        assertThat(service.annuler(6L, "erreur").etat()).isEqualTo(EtatFinDroit.ANNULEE);
    }

    @Test
    void lEcheanceAppliqueLesProgrammeesEtRadieLesEnfantsAyantAtteintLAge() {
        FinDroit retraite = finDroit(TypeFinDroit.DEPART_RETRAITE, EtatFinDroit.PROGRAMMEE);
        when(finDroitRepository.findByEtatAndDateEffetLessThanEqualOrderByDateEffetAsc(EtatFinDroit.PROGRAMMEE, aujourdhui)).thenReturn(
            List.of(retraite)
        );
        AyantDroit enfant = enfant(aujourdhui.minusYears(21).minusDays(3));
        when(
            ayantDroitRepository.findEnfantsCouvertsNesEntre(any(), any(), eq(aujourdhui.minusYears(21)), eq(StatutAyantDroit.ACTIF))
        ).thenReturn(List.of(enfant));

        int appliquees = service.traiterEcheances();

        assertThat(appliquees).isEqualTo(2);
        assertThat(retraite.getEtat()).isEqualTo(EtatFinDroit.APPLIQUEE);
        verify(agentService).changerStatut(eq(1L), eq("RETRAITE"), anyString());
        verify(ayantDroitService).changerStatut(eq(9L), eq("RADIE"), anyString());
    }

    @Test
    void unEnfantSuspenduParRepercussionGardeSaFinDeDroitEnMemoire() {
        AyantDroit enfant = enfant(aujourdhui.minusYears(22));
        enfant.setStatut(StatutAyantDroit.SUSPENDU);
        enfant.setStatutAvantCascade(StatutAyantDroit.ACTIF);
        when(ayantDroitRepository.findEnfantsCouvertsNesEntre(any(), any(), any(), any())).thenReturn(List.of(enfant));

        service.traiterEcheances();

        // La reintegration de l'agent lui rendra RADIE, pas ACTIF.
        assertThat(enfant.getStatutAvantCascade()).isEqualTo(StatutAyantDroit.RADIE);
        assertThat(enfant.getStatut()).isEqualTo(StatutAyantDroit.SUSPENDU);
        verify(ayantDroitService, never()).changerStatut(anyLong(), anyString(), anyString());
    }

    @Test
    void laCarteDUnEnfantNeDepassePasLaLimiteDAge() {
        AyantDroit enfant = enfant(LocalDate.of(2008, 3, 1));

        assertThat(service.plafondDeValidite(agent, enfant)).contains(LocalDate.of(2029, 3, 1));
    }

    @Test
    void laCarteDUnAgentNeDepassePasSaRetraiteProgrammee() {
        FinDroit retraite = finDroit(TypeFinDroit.DEPART_RETRAITE, EtatFinDroit.PROGRAMMEE);
        retraite.setDateEffet(aujourdhui.plusMonths(8));
        when(finDroitRepository.findDeLAgent(1L, EtatFinDroit.PROGRAMMEE)).thenReturn(List.of(retraite));

        assertThat(service.plafondDeValidite(agent, null)).contains(aujourdhui.plusMonths(8));
    }

    @Test
    void lEcheanceMetALaRetraiteLAgentQuiEnAAtteintLAge() {
        agent.setDateNaissance(aujourdhui.minusYears(60));
        FinDroit detachement = finDroit(TypeFinDroit.DETACHEMENT, EtatFinDroit.PROGRAMMEE);
        when(finDroitRepository.findDeLAgent(1L, EtatFinDroit.PROGRAMMEE)).thenReturn(List.of(detachement));
        when(agentRepository.findNesEntre(any(), eq(aujourdhui.minusYears(60)), any())).thenReturn(List.of(agent));

        assertThat(service.traiterEcheances()).isEqualTo(1);

        verify(agentService).changerStatut(eq(1L), eq("RETRAITE"), anyString());
        assertThat(detachement.getEtat()).isEqualTo(EtatFinDroit.ANNULEE);
    }

    @Test
    void laRetraiteProchaineFigureDansLesFinsDeDroitAVenir() {
        agent.setDateNaissance(aujourdhui.plusDays(10).minusYears(60));
        when(agentRepository.findNesEntre(any(), any(), any())).thenReturn(List.of(agent));

        List<FinDroitDTO> aVenir = service.aVenir(30, null, null);

        assertThat(aVenir).hasSize(1);
        assertThat(aVenir.get(0).type()).isEqualTo(TypeFinDroit.DEPART_RETRAITE);
        assertThat(aVenir.get(0).ayantDroitId()).isNull();
    }

    @Test
    void aucuneCarteAPartirDeLAgeDeLaRetraiteNiPourLAgentNiPourSesAyantsDroit() {
        agent.setDateNaissance(aujourdhui.minusYears(60));
        AyantDroit enfant = enfant(aujourdhui.minusYears(5));

        assertThatThrownBy(() -> service.exigerDroitActifPourCarte(agent, null)).isInstanceOf(BadRequestAlertException.class);
        assertThatThrownBy(() -> service.exigerDroitActifPourCarte(agent, enfant)).isInstanceOf(BadRequestAlertException.class);

        agent.setDateNaissance(aujourdhui.minusYears(60).plusDays(1));
        assertThat(service.plafondDeValidite(agent, enfant)).contains(agent.getDateNaissance().plusYears(60));
        service.exigerDroitActifPourCarte(agent, null);
    }

    @Test
    void unAgentDetacheNeSeReintegrePasApresLAgeDeLaRetraite() {
        agent.setStatut(StatutAgent.SUSPENDU);
        agent.setDateNaissance(aujourdhui.minusYears(61));
        when(finDroitRepository.findDeLAgent(1L, EtatFinDroit.APPLIQUEE)).thenReturn(
            List.of(finDroit(TypeFinDroit.DETACHEMENT, EtatFinDroit.APPLIQUEE))
        );

        assertThatThrownBy(() -> service.reintegrerAgent(1L, null, null))
            .isInstanceOf(BadRequestAlertException.class)
            .hasMessageContaining("retraite");
    }

    @Test
    void laRetraiteNeSAppliquePasAUnDetacheALaCnss() {
        agent.setDetache(true);
        agent.setDateNaissance(aujourdhui.minusYears(65));

        assertThat(service.plafondDeValidite(agent, null)).isEmpty();
        service.exigerDroitActifPourCarte(agent, null);
        assertThatThrownBy(() ->
            service.deciderPourAgent(1L, new DecisionFinDroitDTO(TypeFinDroit.DEPART_RETRAITE, aujourdhui, null, null))
        )
            .isInstanceOf(BadRequestAlertException.class)
            .hasMessageContaining("detache");
    }

    @Test
    void lesAutresFinsDeDroitSAppliquentAUnDetacheALaCnss() {
        agent.setDetache(true);

        service.deciderPourAgent(1L, new DecisionFinDroitDTO(TypeFinDroit.DECES, aujourdhui, null, null));

        verify(agentService).changerStatut(eq(1L), eq("DECEDE"), anyString());
    }

    @Test
    void uneRetraiteProgrammeeEstAnnuleeAuLieuDEtreAppliqueeAUnDetache() {
        agent.setDetache(true);
        FinDroit retraite = finDroit(TypeFinDroit.DEPART_RETRAITE, EtatFinDroit.PROGRAMMEE);
        when(finDroitRepository.findByEtatAndDateEffetLessThanEqualOrderByDateEffetAsc(EtatFinDroit.PROGRAMMEE, aujourdhui)).thenReturn(
            List.of(retraite)
        );

        assertThat(service.traiterEcheances()).isZero();

        assertThat(retraite.getEtat()).isEqualTo(EtatFinDroit.ANNULEE);
        verify(agentService, never()).changerStatut(anyLong(), anyString(), anyString());
    }

    @Test
    void laRetraiteAutomatiqueEstLeveeQuandLAgentEstDefiniCommeDetache() {
        agent.setStatut(StatutAgent.RETRAITE);
        FinDroit retraite = finDroit(TypeFinDroit.DEPART_RETRAITE, EtatFinDroit.APPLIQUEE);
        retraite.setCreePar(FinDroitService.AUTEUR_SYSTEME);
        when(finDroitRepository.findDeLAgent(1L, EtatFinDroit.APPLIQUEE)).thenReturn(List.of(retraite));

        service.leverRetraiteInjustifiee(1L);
        verify(agentService, never()).changerStatut(anyLong(), anyString(), anyString());

        agent.setDetache(true);
        service.leverRetraiteInjustifiee(1L);
        verify(agentService).changerStatut(eq(1L), eq("ACTIF"), anyString());
        assertThat(retraite.getEtat()).isEqualTo(EtatFinDroit.LEVEE);
    }

    @Test
    void uneRetraiteDecideeSurUnDetacheSeLeveParUneReintegration() {
        agent.setDetache(true);
        agent.setStatut(StatutAgent.RETRAITE);
        agent.setDateNaissance(aujourdhui.minusYears(62));
        FinDroit retraite = finDroit(TypeFinDroit.DEPART_RETRAITE, EtatFinDroit.APPLIQUEE);
        retraite.setCreePar("awa");
        when(finDroitRepository.findDeLAgent(1L, EtatFinDroit.APPLIQUEE)).thenReturn(List.of(retraite));

        service.leverRetraiteInjustifiee(1L);
        verify(agentService, never()).changerStatut(anyLong(), anyString(), anyString());

        service.reintegrerAgent(1L, null, null);
        verify(agentService).changerStatut(eq(1L), eq("ACTIF"), anyString());
    }

    @Test
    void laRetraiteDUnAgentNeVersEstReporteeAuTrenteEtUnDecembre() {
        agent.setDateNaissance(LocalDate.of(1966, 1, 1));
        assertThat(agent.dateRetraite(60)).isEqualTo(LocalDate.of(2026, 1, 1));

        agent.setNeVers(true);
        assertThat(agent.dateRetraite(60)).isEqualTo(LocalDate.of(2026, 12, 31));
        assertThat(service.plafondDeValidite(agent, null)).contains(LocalDate.of(2026, 12, 31));

        agent.setDetache(true);
        assertThat(agent.dateRetraite(60)).isNull();
    }

    @Test
    void lEcheanceNeMetPasALaRetraiteUnAgentNeVersAvantLeTrenteEtUnDecembre() {
        agent.setDateNaissance(LocalDate.of(aujourdhui.getYear() - 60, 1, 1));
        agent.setNeVers(true);
        when(agentRepository.findNesEntre(any(), eq(aujourdhui.minusYears(60)), any())).thenReturn(List.of(agent));

        boolean dernierJour = aujourdhui.getDayOfYear() == aujourdhui.lengthOfYear();
        assertThat(service.traiterEcheances()).isEqualTo(dernierJour ? 1 : 0);

        agent.setDateNaissance(agent.getDateNaissance().minusYears(1));
        assertThat(service.traiterEcheances()).isEqualTo(1);
    }

    @Test
    void laRetraitePoseeTropTotEstLeveeQuandLAgentEstDefiniNeVers() {
        // L'annee prochaine, pour que le 31 decembre soit a venir quel que soit le jour du test.
        agent.setDateNaissance(LocalDate.of(aujourdhui.getYear() - 59, 1, 1));
        agent.setNeVers(true);
        agent.setStatut(StatutAgent.RETRAITE);
        FinDroit retraite = finDroit(TypeFinDroit.DEPART_RETRAITE, EtatFinDroit.APPLIQUEE);
        when(finDroitRepository.findDeLAgent(1L, EtatFinDroit.APPLIQUEE)).thenReturn(List.of(retraite));

        retraite.setCreePar("awa");
        service.leverRetraiteInjustifiee(1L);
        verify(agentService, never()).changerStatut(anyLong(), anyString(), anyString());

        retraite.setCreePar(FinDroitService.AUTEUR_SYSTEME);
        service.leverRetraiteInjustifiee(1L);
        verify(agentService).changerStatut(eq(1L), eq("ACTIF"), anyString());
        assertThat(retraite.getMotifCloture()).contains("31/12");
    }

    private FinDroit finDroit(TypeFinDroit type, EtatFinDroit etat) {
        FinDroit finDroit = new FinDroit();
        finDroit.setId(100L);
        finDroit.setType(type);
        finDroit.setEtat(etat);
        finDroit.setDateEffet(aujourdhui);
        finDroit.setAgent(agent);
        return finDroit;
    }

    private AyantDroit enfant(LocalDate naissance) {
        AyantDroit enfant = new AyantDroit();
        enfant.setId(9L);
        enfant.setLien(LienParente.ENFANT);
        enfant.setStatut(StatutAyantDroit.ACTIF);
        enfant.setDateNaissance(naissance);
        enfant.setAgent(agent);
        return enfant;
    }
}
