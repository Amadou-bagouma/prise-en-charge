package com.mycompany.myapp.web.filter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class ContexteJournalFilterTest {

    private final ContexteJournalFilter filtre = new ContexteJournalFilter();
    private final ListAppender<ILoggingEvent> lignes = new ListAppender<>();
    private Logger logger;

    @BeforeEach
    void setUp() {
        logger = (Logger) LoggerFactory.getLogger(ContexteJournalFilter.class);
        logger.setLevel(Level.INFO);
        lignes.start();
        logger.addAppender(lignes);
    }

    @AfterEach
    void tearDown() {
        logger.detachAppender(lignes);
        logger.setLevel(null);
        SecurityContextHolder.clearContext();
        MDC.clear();
    }

    @Test
    void ecritQuiQuoiDOuEtLeResultatSansLesParametres() throws Exception {
        MockHttpServletRequest request = requete("GET", "/api/agents/42");
        request.setQueryString("nom=Secret");
        request.setRemoteAddr("192.0.2.12");
        MockHttpServletResponse response = new MockHttpServletResponse();
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("amina", "mot-de-passe"));

        filtre.doFilter(request, response, (req, res) -> new ContexteJournalFilter.Compte().doFilter(req, res, (r, s) -> {}));

        assertThat(lignes.list).hasSize(1);
        ILoggingEvent ligne = lignes.list.get(0);
        assertThat(ligne.getLevel()).isEqualTo(Level.INFO);
        assertThat(ligne.getFormattedMessage()).startsWith("Acces statut=200 duree=");
        assertThat(ligne.getMDCPropertyMap())
            .containsEntry("utilisateur", "amina")
            .containsEntry("adresse", "192.0.2.12")
            .containsEntry("methode", "GET")
            .containsEntry("chemin", "/api/agents/42")
            .containsEntry("requete", response.getHeader("X-Request-Id"));
        assertThat(ligne.getMDCPropertyMap().toString()).doesNotContain("Secret", "mot-de-passe");
    }

    @Test
    void neLaisseRienDerriereLaRequete() throws Exception {
        filtre.doFilter(requete("GET", "/api/agents"), new MockHttpServletResponse(), (req, res) -> {});

        assertThat(MDC.get(ContexteJournalFilter.REQUETE)).isNull();
        assertThat(MDC.get(ContexteJournalFilter.CHEMIN)).isNull();
    }

    @Test
    void gardeUnNumeroSainEtRemplaceUnNumeroForge() throws Exception {
        MockHttpServletRequest sain = requete("GET", "/api/agents");
        sain.addHeader("X-Request-Id", "abc-12345");
        MockHttpServletResponse reponseSaine = new MockHttpServletResponse();
        filtre.doFilter(sain, reponseSaine, (req, res) -> {});

        MockHttpServletRequest forge = requete("GET", "/api/agents");
        forge.addHeader("X-Request-Id", "abc-12345 fausse ligne");
        MockHttpServletResponse reponseForgee = new MockHttpServletResponse();
        filtre.doFilter(forge, reponseForgee, (req, res) -> {});

        assertThat(reponseSaine.getHeader("X-Request-Id")).isEqualTo("abc-12345");
        assertThat(reponseForgee.getHeader("X-Request-Id")).doesNotContain("fausse");
    }

    @Test
    void signaleUnRefusDeDroit() throws Exception {
        filtre.doFilter(requete("DELETE", "/api/agents/42"), new MockHttpServletResponse(), (req, res) ->
            ((HttpServletResponse) res).setStatus(HttpServletResponse.SC_FORBIDDEN)
        );

        assertThat(lignes.list.get(0).getLevel()).isEqualTo(Level.WARN);
        assertThat(lignes.list.get(0).getFormattedMessage()).startsWith("Acces statut=403");
    }

    @Test
    void compteUneExceptionCommeUneErreur500() {
        assertThatThrownBy(() ->
            filtre.doFilter(requete("GET", "/api/agents"), new MockHttpServletResponse(), (req, res) -> {
                throw new IOException("panne");
            })
        ).isInstanceOf(IOException.class);

        assertThat(lignes.list.get(0).getFormattedMessage()).startsWith("Acces statut=500");
    }

    @Test
    void ignoreLesFichiersDeLInterfaceEtLesSondes() throws Exception {
        filtre.doFilter(requete("GET", "/main.js"), new MockHttpServletResponse(), (req, res) -> {});
        filtre.doFilter(requete("GET", "/management/health"), new MockHttpServletResponse(), (req, res) -> {});

        assertThat(lignes.list).isEmpty();
    }

    private static MockHttpServletRequest requete(String methode, String chemin) {
        return new MockHttpServletRequest(methode, chemin);
    }
}
