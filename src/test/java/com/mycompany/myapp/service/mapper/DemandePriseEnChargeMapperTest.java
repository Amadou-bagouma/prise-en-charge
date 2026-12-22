package com.mycompany.myapp.service.mapper;

import static com.mycompany.myapp.domain.DemandePriseEnChargeAsserts.*;
import static com.mycompany.myapp.domain.DemandePriseEnChargeTestSamples.*;
import static org.assertj.core.api.Assertions.assertThat;

import com.mycompany.myapp.domain.Agent;
import com.mycompany.myapp.domain.AyantDroit;
import com.mycompany.myapp.domain.DemandePriseEnCharge;
import com.mycompany.myapp.security.ActionsConstants;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class DemandePriseEnChargeMapperTest {

    private DemandePriseEnChargeMapper demandePriseEnChargeMapper;

    @BeforeEach
    void setUp() {
        demandePriseEnChargeMapper = new DemandePriseEnChargeMapperImpl();
    }

    @AfterEach
    void deconnecter() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldConvertToDtoAndBack() {
        var expected = getDemandePriseEnChargeSample1();
        var actual = demandePriseEnChargeMapper.toEntity(demandePriseEnChargeMapper.toDto(expected));
        assertDemandePriseEnChargeAllPropertiesEquals(expected, actual);
    }

    @Test
    void shouldGiveTheNamesToWhoMayConsultThem() {
        connecter(ActionsConstants.DEMANDE_CONSULTER, ActionsConstants.AGENT_CONSULTER, ActionsConstants.AYANT_DROIT_CONSULTER);

        var dto = demandePriseEnChargeMapper.toDto(demande());

        assertThat(dto.getAgent().getNom()).isEqualTo("SOULEY");
        assertThat(dto.getAgent().getPrenom()).isEqualTo("Hadiza");
        assertThat(dto.getAyantDroit().getNom()).isEqualTo("SOULEY");
        assertThat(dto.getAyantDroit().getPrenom()).isEqualTo("Rahila");
    }

    @Test
    void shouldKeepOnlyTheMatriculeWithoutTheRight() {
        connecter(ActionsConstants.DEMANDE_CONSULTER);

        var dto = demandePriseEnChargeMapper.toDto(demande());

        assertThat(dto.getAgent().getMatricule()).isEqualTo("3060");
        assertThat(dto.getAgent().getNom()).isNull();
        assertThat(dto.getAgent().getPrenom()).isNull();
        assertThat(dto.getAyantDroit().getId()).isEqualTo(9L);
        assertThat(dto.getAyantDroit().getNom()).isNull();
        assertThat(dto.getAyantDroit().getPrenom()).isNull();
    }

    @Test
    void shouldTreatEachRightSeparately() {
        connecter(ActionsConstants.AGENT_CONSULTER);

        var dto = demandePriseEnChargeMapper.toDto(demande());

        assertThat(dto.getAgent().getNom()).isEqualTo("SOULEY");
        assertThat(dto.getAyantDroit().getNom()).isNull();
    }

    private static void connecter(String... droits) {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("awa", null, droits));
    }

    private static DemandePriseEnCharge demande() {
        Agent agent = new Agent();
        agent.setId(5L);
        agent.setMatricule("3060");
        agent.setNom("SOULEY");
        agent.setPrenom("Hadiza");
        AyantDroit ayantDroit = new AyantDroit();
        ayantDroit.setId(9L);
        ayantDroit.setNom("SOULEY");
        ayantDroit.setPrenom("Rahila");
        DemandePriseEnCharge demande = new DemandePriseEnCharge();
        demande.setId(1L);
        demande.setAgent(agent);
        demande.setAyantDroit(ayantDroit);
        return demande;
    }
}
