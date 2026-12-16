package com.mycompany.myapp.service.impl;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mycompany.myapp.domain.AyantDroit;
import com.mycompany.myapp.domain.enumeration.StatutValidationAyantDroit;
import com.mycompany.myapp.repository.AgentRepository;
import com.mycompany.myapp.repository.AyantDroitRepository;
import com.mycompany.myapp.security.AuthoritiesConstants;
import com.mycompany.myapp.service.GenerateurCodeAyantDroit;
import com.mycompany.myapp.service.JournalActions;
import com.mycompany.myapp.service.mapper.AyantDroitMapper;
import com.mycompany.myapp.web.rest.errors.BadRequestAlertException;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;

@ExtendWith(MockitoExtension.class)
class AyantDroitServiceImplTest {

    @Mock
    private AyantDroitRepository ayantDroitRepository;

    @Mock
    private AyantDroitMapper ayantDroitMapper;

    @Mock
    private AgentRepository agentRepository;

    @Mock
    private GenerateurCodeAyantDroit generateurCodeAyantDroit;

    @Mock
    private JournalActions journal;

    private AyantDroitServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new AyantDroitServiceImpl(ayantDroitRepository, ayantDroitMapper, agentRepository, generateurCodeAyantDroit, journal);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void validatedAyantDroitCannotBeDeletedEvenByAdministrator() {
        AyantDroit ayantDroit = new AyantDroit();
        ayantDroit.setId(1L);
        ayantDroit.setStatutValidation(StatutValidationAyantDroit.VALIDE);
        when(ayantDroitRepository.findById(1L)).thenReturn(Optional.of(ayantDroit));
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken("admin", "password", AuthorityUtils.createAuthorityList(AuthoritiesConstants.ADMIN))
        );

        assertThatThrownBy(() -> service.delete(1L)).isInstanceOf(BadRequestAlertException.class);

        verify(ayantDroitRepository, never()).deleteById(1L);
    }
}
