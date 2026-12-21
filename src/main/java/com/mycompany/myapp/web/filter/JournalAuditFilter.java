package com.mycompany.myapp.web.filter;

import com.mycompany.myapp.service.JournalAuditService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Set;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.filter.OncePerRequestFilter;

/** Records API writes and their HTTP outcome without retaining request bodies. */
public class JournalAuditFilter extends OncePerRequestFilter {

    private static final Logger LOG = LoggerFactory.getLogger(JournalAuditFilter.class);

    private static final Set<String> METHODES_ECRITURE = Set.of("POST", "PUT", "PATCH", "DELETE");

    private static final Pattern IDENTIFIANT_NUMERIQUE = Pattern.compile("\\d+");

    private final JournalAuditService journalAuditService;

    public JournalAuditFilter(JournalAuditService journalAuditService) {
        this.journalAuditService = journalAuditService;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String chemin = cheminSansContexte(request);
        return (
            !chemin.startsWith("/api/") ||
            chemin.equals("/api/authenticate") ||
            chemin.startsWith("/api/journaux-audit/") ||
            chemin.equals("/api/journaux-audit") ||
            !METHODES_ECRITURE.contains(request.getMethod())
        );
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
        throws ServletException, IOException {
        int statutHttp = HttpServletResponse.SC_OK;
        try {
            filterChain.doFilter(request, response);
            statutHttp = response.getStatus();
        } catch (IOException | ServletException | RuntimeException exception) {
            statutHttp =
                response.getStatus() >= HttpServletResponse.SC_BAD_REQUEST
                    ? response.getStatus()
                    : HttpServletResponse.SC_INTERNAL_SERVER_ERROR;
            throw exception;
        } finally {
            try {
                enregistrer(request, response, statutHttp);
            } catch (RuntimeException exception) {
                LOG.error(
                    "Impossible d'enregistrer l'ecriture API {} {} dans le journal d'audit",
                    request.getMethod(),
                    request.getRequestURI(),
                    exception
                );
            }
        }
    }

    private void enregistrer(HttpServletRequest request, HttpServletResponse response, int statutHttp) {
        String chemin = cheminSansContexte(request);
        String[] segments = chemin.substring("/api/".length()).split("/");
        String ressource = segments.length == 0 ? "api" : tronquer(segments[0], 150);
        String identifiant = identifierDepuisChemin(segments);
        if ("POST".equals(request.getMethod())) {
            String depuisLocation = identifierDepuisLocation(response);
            if (depuisLocation != null) {
                identifiant = depuisLocation;
            }
        }
        journalAuditService.enregistrer(request.getMethod(), ressource, identifiant, statutHttp, tronquer(request.getRemoteAddr(), 45));
    }

    private String identifierDepuisLocation(HttpServletResponse response) {
        String location = response.getHeader("Location");
        if (location == null || location.isBlank()) {
            return null;
        }
        return identifierDepuisChemin(location.split("[/?#]"));
    }

    private String identifierDepuisChemin(String[] segments) {
        for (int i = 1; i < segments.length; i++) {
            if (IDENTIFIANT_NUMERIQUE.matcher(segments[i]).matches()) {
                return segments[i];
            }
        }
        return null;
    }

    private static String cheminSansContexte(HttpServletRequest request) {
        return request.getRequestURI().substring(request.getContextPath().length());
    }

    private static String tronquer(String valeur, int longueurMax) {
        return valeur == null || valeur.length() <= longueurMax ? valeur : valeur.substring(0, longueurMax);
    }
}
