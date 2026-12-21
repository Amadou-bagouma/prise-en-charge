package com.mycompany.myapp.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mycompany.myapp.domain.JournalAudit;
import com.mycompany.myapp.repository.JournalAuditRepository;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class JournalAuditServiceTest {

    private final JournalAuditRepository journalAuditRepository = mock(JournalAuditRepository.class);

    private final JournalAuditService journalAuditService = new JournalAuditService(journalAuditRepository);

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void savesActorAndAuditMetadata() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("audit-user", "secret", List.of()));
        when(journalAuditRepository.save(any(JournalAudit.class))).thenAnswer(invocation -> invocation.getArgument(0));

        journalAuditService.enregistrer("PUT", "agents", "21", 200, "192.0.2.1");

        ArgumentCaptor<JournalAudit> capture = ArgumentCaptor.forClass(JournalAudit.class);
        verify(journalAuditRepository).save(capture.capture());
        JournalAudit entree = capture.getValue();
        assertThat(entree.getDateAction()).isNotNull();
        assertThat(entree.getUtilisateur()).isEqualTo("audit-user");
        assertThat(entree.getMethodeHttp()).isEqualTo("PUT");
        assertThat(entree.getRessource()).isEqualTo("agents");
        assertThat(entree.getIdentifiantRessource()).isEqualTo("21");
        assertThat(entree.getStatutHttp()).isEqualTo(200);
        assertThat(entree.getAdresseIp()).isEqualTo("192.0.2.1");
    }
}
