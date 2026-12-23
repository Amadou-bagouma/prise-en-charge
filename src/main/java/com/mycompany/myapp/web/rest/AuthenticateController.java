package com.mycompany.myapp.web.rest;

import static com.mycompany.myapp.security.SecurityUtils.AUTHORITIES_CLAIM;
import static com.mycompany.myapp.security.SecurityUtils.JWT_ALGORITHM;
import static com.mycompany.myapp.security.SecurityUtils.USER_ID_CLAIM;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.mycompany.myapp.repository.UserRepository;
import com.mycompany.myapp.security.DomainUserDetailsService.UserWithId;
import com.mycompany.myapp.security.UserNotActivatedException;
import com.mycompany.myapp.web.filter.ContexteJournalFilter;
import com.mycompany.myapp.web.rest.vm.LoginVM;
import jakarta.validation.Valid;
import java.security.Principal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.web.bind.annotation.*;

/**
 * Controller to authenticate users.
 */
@RestController
@RequestMapping("/api")
public class AuthenticateController {

    private static final Logger LOG = LoggerFactory.getLogger(AuthenticateController.class);

    private final JwtEncoder jwtEncoder;

    @Value("${jhipster.security.authentication.jwt.token-validity-in-seconds:0}")
    private long tokenValidityInSeconds;

    @Value("${jhipster.security.authentication.jwt.token-validity-in-seconds-for-remember-me:0}")
    private long tokenValidityInSecondsForRememberMe;

    private final AuthenticationManagerBuilder authenticationManagerBuilder;

    private final UserRepository userRepository;

    public AuthenticateController(
        JwtEncoder jwtEncoder,
        AuthenticationManagerBuilder authenticationManagerBuilder,
        UserRepository userRepository
    ) {
        this.jwtEncoder = jwtEncoder;
        this.authenticationManagerBuilder = authenticationManagerBuilder;
        this.userRepository = userRepository;
    }

    @PostMapping("/authenticate")
    public ResponseEntity<JWTToken> authorize(@Valid @RequestBody LoginVM loginVM) {
        var authenticationToken = new UsernamePasswordAuthenticationToken(loginVM.getUsername(), loginVM.getPassword());

        Authentication authentication = authentifier(authenticationToken);
        SecurityContextHolder.getContext().setAuthentication(authentication);
        String jwt = this.createToken(authentication, loginVM.isRememberMe());
        MDC.put(ContexteJournalFilter.UTILISATEUR, authentication.getName());
        LOG.info("Connexion reussie pour le compte {}", authentication.getName());
        var httpHeaders = new HttpHeaders();
        httpHeaders.setBearerAuth(jwt);
        return new ResponseEntity<>(new JWTToken(jwt), httpHeaders, HttpStatus.OK);
    }

    /**
     * Verifie l'identifiant et le mot de passe.
     *
     * <p>Mot de passe faux, identifiant inconnu et compte ferme recoivent la meme reponse 401 : dire que
     * le compte est ferme apprendrait a n'importe qui qu'il existe. Le vrai motif n'est que dans les logs.
     * Une panne (base injoignable...) n'est pas un refus : elle remonte telle quelle.
     */
    private Authentication authentifier(UsernamePasswordAuthenticationToken demande) {
        try {
            return authenticationManagerBuilder.getObject().authenticate(demande);
        } catch (AuthenticationException e) {
            boolean compteFerme = e.getCause() instanceof UserNotActivatedException;
            if (!compteFerme && !(e instanceof BadCredentialsException)) {
                throw e;
            }
            LOG.warn(
                "Connexion refusee pour {} : {}",
                compteVise(demande.getName()),
                compteFerme ? "compte ferme" : "identifiant ou mot de passe incorrect"
            );
            // Sans la cause : ExceptionTranslator en recopierait le message dans la reponse.
            throw new BadCredentialsException("Identifiant ou mot de passe incorrect");
        }
    }

    /**
     * Le compte vise par une connexion refusee, seulement s'il existe : une saisie inconnue n'est pas
     * recopiee, car il arrive que l'on tape son mot de passe a la place de son identifiant.
     */
    private String compteVise(String saisie) {
        return userRepository
            .findOneByLogin(saisie.toLowerCase(Locale.ENGLISH))
            .or(() -> userRepository.findOneByEmailIgnoreCase(saisie))
            .map(compte -> "le compte " + compte.getLogin())
            .orElse("un identifiant inconnu");
    }

    /**
     * {@code GET /authenticate} : check if the user is authenticated.
     *
     * @return the {@link ResponseEntity} with status {@code 204 (No Content)},
     * or with status {@code 401 (Unauthorized)} if not authenticated.
     */
    @GetMapping("/authenticate")
    public ResponseEntity<Void> isAuthenticated(Principal principal) {
        LOG.debug("REST request to check if the current user is authenticated");
        return ResponseEntity.status(principal == null ? HttpStatus.UNAUTHORIZED : HttpStatus.NO_CONTENT).build();
    }

    public String createToken(Authentication authentication, boolean rememberMe) {
        String authorities = authentication.getAuthorities().stream().map(GrantedAuthority::getAuthority).collect(Collectors.joining(" "));

        var now = Instant.now();
        Instant validity;
        if (rememberMe) {
            validity = now.plus(this.tokenValidityInSecondsForRememberMe, ChronoUnit.SECONDS);
        } else {
            validity = now.plus(this.tokenValidityInSeconds, ChronoUnit.SECONDS);
        }

        // @formatter:off
        JwtClaimsSet.Builder builder = JwtClaimsSet.builder()
            .issuedAt(now)
            .expiresAt(validity)
            .subject(authentication.getName())
            .claim(AUTHORITIES_CLAIM, authorities);
        if (authentication.getPrincipal() instanceof UserWithId user) {
            builder.claim(USER_ID_CLAIM, user.getId());
        }

        JwsHeader jwsHeader = JwsHeader.with(JWT_ALGORITHM).build();
        return this.jwtEncoder.encode(JwtEncoderParameters.from(jwsHeader, builder.build())).getTokenValue();
    }

    /**
     * Object to return as body in JWT Authentication.
     */
    static class JWTToken {

        private String idToken;

        JWTToken(String idToken) {
            this.idToken = idToken;
        }

        @JsonProperty("id_token")
        String getIdToken() {
            return idToken;
        }

        void setIdToken(String idToken) {
            this.idToken = idToken;
        }
    }
}
