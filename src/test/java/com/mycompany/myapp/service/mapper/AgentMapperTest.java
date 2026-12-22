package com.mycompany.myapp.service.mapper;

import static com.mycompany.myapp.domain.AgentAsserts.*;
import static com.mycompany.myapp.domain.AgentTestSamples.*;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AgentMapperTest {

    private AgentMapper agentMapper;

    @BeforeEach
    void setUp() {
        agentMapper = new AgentMapperImpl();
    }

    @Test
    void shouldConvertToDtoAndBack() {
        var expected = getAgentSample1();
        var actual = agentMapper.toEntity(agentMapper.toDto(expected));
        assertAgentAllPropertiesEquals(expected, actual);
    }

    @Test
    void shouldLeaveOutOnlyThePhoto() {
        var agent = getAgentSample1();
        agent.setPhoto(new byte[] { 1, 2, 3 });

        var dto = agentMapper.toDtoSansPhoto(agent);

        assertThat(dto.getPhoto()).isNull();
        assertThat(dto.getNom()).isEqualTo(agent.getNom());
        assertThat(agentMapper.toDto(agent).getPhoto()).isNotNull();
    }
}
