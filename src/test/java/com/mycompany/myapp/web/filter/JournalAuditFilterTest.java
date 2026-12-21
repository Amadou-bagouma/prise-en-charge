package com.mycompany.myapp.web.filter;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.mycompany.myapp.service.JournalAuditService;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class JournalAuditFilterTest {

    private JournalAuditService journalAuditService;

    private JournalAuditFilter journalAuditFilter;

    @BeforeEach
    void setUp() {
        journalAuditService = mock(JournalAuditService.class);
        journalAuditFilter = new JournalAuditFilter(journalAuditService);
    }

    @Test
    void recordsWriteMethodTargetStatusAndRemoteAddress() throws Exception {
        MockHttpServletRequest request = request("PATCH", "/app/api/demande-prise-en-charges/42/soumettre");
        request.setContextPath("/app");
        request.setRemoteAddr("192.0.2.12");
        MockHttpServletResponse response = new MockHttpServletResponse();

        journalAuditFilter.doFilter(request, response, (req, res) -> ((HttpServletResponse) res).setStatus(409));

        verify(journalAuditService).enregistrer("PATCH", "demande-prise-en-charges", "42", 409, "192.0.2.12");
    }

    @Test
    void getsCreatedResourceIdFromLocationHeader() throws Exception {
        MockHttpServletRequest request = request("POST", "/api/agents");
        MockHttpServletResponse response = new MockHttpServletResponse();

        journalAuditFilter.doFilter(request, response, (req, res) -> {
            ((HttpServletResponse) res).setStatus(HttpServletResponse.SC_CREATED);
            ((HttpServletResponse) res).setHeader("Location", "/api/agents/57");
        });

        verify(journalAuditService).enregistrer("POST", "agents", "57", HttpServletResponse.SC_CREATED, "127.0.0.1");
    }

    @Test
    void doesNotRecordReadRequests() throws Exception {
        MockHttpServletRequest request = request("GET", "/api/agents");
        MockHttpServletResponse response = new MockHttpServletResponse();

        journalAuditFilter.doFilter(request, response, (req, res) -> ((HttpServletResponse) res).setStatus(HttpServletResponse.SC_OK));

        verifyNoInteractions(journalAuditService);
    }

    @Test
    void recordsServerFailureBeforeRethrowing() {
        MockHttpServletRequest request = request("DELETE", "/api/agents/19");
        MockHttpServletResponse response = new MockHttpServletResponse();

        Assertions.assertThatThrownBy(() ->
            journalAuditFilter.doFilter(request, response, (req, res) -> {
                throw new IOException("failed request");
            })
        ).isInstanceOf(IOException.class);

        verify(journalAuditService).enregistrer("DELETE", "agents", "19", HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "127.0.0.1");
    }

    private MockHttpServletRequest request(String method, String uri) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setMethod(method);
        request.setRequestURI(uri);
        return request;
    }
}
