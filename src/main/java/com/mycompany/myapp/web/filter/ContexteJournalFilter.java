package com.mycompany.myapp.web.filter;

import com.mycompany.myapp.security.SecurityUtils;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.slf4j.event.Level;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Donne a chaque ligne de log son contexte (numero de requete, compte, adresse, chemin) et ecrit une
 * ligne par appel a l'API : qui, quoi, d'ou, avec quel resultat et en combien de temps.
 *
 * <p>Ni le corps des requetes, ni les parametres d'adresse n'y figurent : une recherche porte un nom ou
 * un matricule, un lien de reinitialisation porte sa cle, et l'ouverture du canal d'avis son jeton.
 *
 * <p>Ce filtre passe en premier, pour que les refus de la securite soient traces aussi. Le compte n'est
 * connu que plus loin : {@link Compte} le pose une fois le jeton lu.
 */
public class ContexteJournalFilter extends OncePerRequestFilter {

    public static final String EN_TETE_REQUETE = "X-Request-Id";

    public static final String REQUETE = "requete";
    public static final String UTILISATEUR = "utilisateur";
    public static final String ADRESSE = "adresse";
    public static final String METHODE = "methode";
    public static final String CHEMIN = "chemin";

    private static final Logger LOG = LoggerFactory.getLogger(ContexteJournalFilter.class);

    private static final Pattern NUMERO_ADMIS = Pattern.compile("[A-Za-z0-9-]{8,64}");

    private static final Pattern CARACTERES_DE_CONTROLE = Pattern.compile("\\p{Cntrl}");

    private static final int LONGUEUR_MAX = 200;

    private static final long LENT_MS = 3000;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
        throws ServletException, IOException {
        String chemin = request.getRequestURI().substring(request.getContextPath().length());
        String numero = numeroDeRequete(request);
        long debut = System.nanoTime();
        boolean echec = true;

        MDC.put(REQUETE, numero);
        MDC.put(ADRESSE, nettoyer(request.getRemoteAddr()));
        MDC.put(METHODE, nettoyer(request.getMethod()));
        MDC.put(CHEMIN, nettoyer(chemin));
        response.setHeader(EN_TETE_REQUETE, numero);
        try {
            filterChain.doFilter(request, response);
            echec = false;
        } finally {
            try {
                if (aTracer(chemin)) {
                    tracer(statut(response, echec), TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - debut));
                }
            } finally {
                MDC.remove(REQUETE);
                MDC.remove(UTILISATEUR);
                MDC.remove(ADRESSE);
                MDC.remove(METHODE);
                MDC.remove(CHEMIN);
            }
        }
    }

    /** Une exception qui remonte jusqu'ici deviendra une erreur 500, que la reponse n'annonce pas encore. */
    private static int statut(HttpServletResponse response, boolean echec) {
        return echec && response.getStatus() < HttpServletResponse.SC_BAD_REQUEST
            ? HttpServletResponse.SC_INTERNAL_SERVER_ERROR
            : response.getStatus();
    }

    private static void tracer(int statut, long duree) {
        boolean anormal =
            statut >= HttpServletResponse.SC_INTERNAL_SERVER_ERROR || statut == HttpServletResponse.SC_FORBIDDEN || duree >= LENT_MS;
        LOG.atLevel(anormal ? Level.WARN : Level.INFO).log("Acces statut={} duree={}ms{}", statut, duree, duree >= LENT_MS ? " LENT" : "");
    }

    /** L'API et l'administration ; les sondes de surveillance et les fichiers de l'interface noieraient le reste. */
    private static boolean aTracer(String chemin) {
        return (
            chemin.startsWith("/api/") ||
            chemin.startsWith("/v3/api-docs") ||
            (chemin.startsWith("/management/") &&
                !chemin.startsWith("/management/health") &&
                !chemin.startsWith("/management/info") &&
                !chemin.startsWith("/management/prometheus"))
        );
    }

    /** Le numero donne par un serveur frontal est garde s'il est sain ; sinon il permettrait d'ecrire dans les logs. */
    private static String numeroDeRequete(HttpServletRequest request) {
        String recu = request.getHeader(EN_TETE_REQUETE);
        return recu != null && NUMERO_ADMIS.matcher(recu).matches() ? recu : UUID.randomUUID().toString();
    }

    private static String nettoyer(String valeur) {
        if (valeur == null) {
            return "";
        }
        String propre = CARACTERES_DE_CONTROLE.matcher(valeur).replaceAll("_");
        return propre.length() <= LONGUEUR_MAX ? propre : propre.substring(0, LONGUEUR_MAX);
    }

    /** Ajoute le compte au contexte, des que le jeton a ete lu. */
    public static class Compte extends OncePerRequestFilter {

        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
            SecurityUtils.getCurrentUserLogin().ifPresent(login -> MDC.put(UTILISATEUR, nettoyer(login)));
            filterChain.doFilter(request, response);
        }
    }
}
