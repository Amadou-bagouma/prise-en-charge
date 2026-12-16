package com.mycompany.myapp.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mycompany.myapp.domain.Agent;
import com.mycompany.myapp.domain.enumeration.StatutValidationAgent;
import com.mycompany.myapp.repository.AgentRepository;
import com.mycompany.myapp.repository.AyantDroitRepository;
import com.mycompany.myapp.service.JournalActions;
import com.mycompany.myapp.service.RepercussionStatutAyantDroit;
import com.mycompany.myapp.service.dto.AgentDTO;
import com.mycompany.myapp.service.mapper.AgentMapper;
import com.mycompany.myapp.web.rest.errors.BadRequestAlertException;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AgentServiceImplTest {

    @Mock
    private AgentRepository agentRepository;

    @Mock
    private AgentMapper agentMapper;

    @Mock
    private AyantDroitRepository ayantDroitRepository;

    @Mock
    private RepercussionStatutAyantDroit repercussion;

    @Mock
    private JournalActions journal;

    private AgentServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new AgentServiceImpl(agentRepository, agentMapper, ayantDroitRepository, repercussion, journal);
    }

    @Test
    void newAgentIsSavedPendingValidation() {
        Agent agent = new Agent();
        when(agentMapper.toEntity(any(AgentDTO.class))).thenReturn(agent);
        when(agentRepository.save(any(Agent.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.save(new AgentDTO());

        assertThat(agent.getStatutValidation()).isEqualTo(StatutValidationAgent.EN_SAISIE);
        assertThat(agent.getDateValidation()).isNull();
    }

    @Test
    void validatingAnAgentRecordsItsValidationDate() {
        Agent agent = new Agent();
        agent.setId(1L);
        when(agentRepository.findById(1L)).thenReturn(Optional.of(agent));
        when(agentRepository.save(agent)).thenReturn(agent);

        service.valider(1L);

        assertThat(agent.getStatutValidation()).isEqualTo(StatutValidationAgent.VALIDE);
        assertThat(agent.getDateValidation()).isNotNull();
        verify(journal).surBeneficiaire(JournalActions.CIBLE_AGENT, 1L, "VALIDATION_AGENT", "Dossier de l'agent verifie et valide.");
    }

    @Test
    void validatedAgentCannotBeDeleted() {
        Agent agent = new Agent();
        agent.setId(1L);
        agent.setStatutValidation(StatutValidationAgent.VALIDE);
        when(agentRepository.findById(1L)).thenReturn(Optional.of(agent));

        assertThatThrownBy(() -> service.delete(1L)).isInstanceOf(BadRequestAlertException.class);

        verify(agentRepository, never()).deleteById(1L);
    }
}
