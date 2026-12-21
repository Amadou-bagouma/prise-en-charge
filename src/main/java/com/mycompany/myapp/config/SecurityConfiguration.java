package com.mycompany.myapp.config;

import static org.springframework.security.config.Customizer.withDefaults;

import com.mycompany.myapp.repository.UserRepository;
import com.mycompany.myapp.security.*;
import com.mycompany.myapp.service.JournalAuditService;
import com.mycompany.myapp.web.filter.JournalAuditFilter;
import com.mycompany.myapp.web.filter.MustChangePasswordFilter;
import com.mycompany.myapp.web.filter.SpaWebFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer.FrameOptionsConfig;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.access.BearerTokenAccessDeniedHandler;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import tech.jhipster.config.JHipsterProperties;

@Configuration
@EnableMethodSecurity(securedEnabled = true)
public class SecurityConfiguration {

    private final JHipsterProperties jHipsterProperties;

    private final UserRepository userRepository;

    private final JournalAuditService journalAuditService;

    public SecurityConfiguration(
        JHipsterProperties jHipsterProperties,
        UserRepository userRepository,
        JournalAuditService journalAuditService
    ) {
        this.jHipsterProperties = jHipsterProperties;
        this.userRepository = userRepository;
        this.journalAuditService = journalAuditService;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) {
        http.cors(withDefaults())
            .csrf(csrf -> csrf.disable())
            .addFilterAfter(new SpaWebFilter(), BasicAuthenticationFilter.class)
            .addFilterAfter(new MustChangePasswordFilter(userRepository), SpaWebFilter.class)
            .addFilterAfter(new JournalAuditFilter(journalAuditService), AnonymousAuthenticationFilter.class)
            .headers(headers ->
                headers
                    .contentSecurityPolicy(csp -> csp.policyDirectives(jHipsterProperties.getSecurity().getContentSecurityPolicy()))
                    .frameOptions(FrameOptionsConfig::sameOrigin)
                    .referrerPolicy(referrer -> referrer.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
                    .permissionsPolicyHeader(permissions ->
                        permissions.policy(
                            "camera=(), fullscreen=(self), geolocation=(), gyroscope=(), magnetometer=(), microphone=(), midi=(), payment=(), sync-xhr=()"
                        )
                    )
            )
            .authorizeHttpRequests(authz ->
                // prettier-ignore
                authz
                    .requestMatchers("/index.html", "/*.js", "/*.txt", "/*.json", "/*.map", "/*.css").permitAll()
                    .requestMatchers("/*.ico", "/*.png", "/*.svg", "/*.webapp").permitAll()
                    .requestMatchers("/content/**").permitAll()
                    .requestMatchers("/resources/**").permitAll()
                    .requestMatchers("/swagger-ui/**").permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/authenticate").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/authenticate").permitAll()
                    .requestMatchers("/api/register").permitAll()
                    .requestMatchers("/api/activate").permitAll()
                    .requestMatchers("/api/account/reset-password/init").permitAll()
                    .requestMatchers("/api/account/reset-password/finish").permitAll()
                    .requestMatchers("/api/admin/**").hasAuthority(AuthoritiesConstants.ADMIN)
                    // Gestion, Region, Direction and Profil are reference/master data: any authenticated
                    // user may read them (e.g. to populate pickers on Agent/DemandePriseEnCharge/User
                    // forms), but only admins may create, update or delete them.
                    .requestMatchers(
                        HttpMethod.POST,
                        "/api/gestions/**",
                        "/api/regions/**",
                        "/api/directions/**",
                        "/api/profils/**"
                    ).hasAuthority(AuthoritiesConstants.ADMIN)
                    .requestMatchers(
                        HttpMethod.PUT,
                        "/api/gestions/**",
                        "/api/regions/**",
                        "/api/directions/**",
                        "/api/profils/**"
                    ).hasAuthority(AuthoritiesConstants.ADMIN)
                    .requestMatchers(
                        HttpMethod.PATCH,
                        "/api/gestions/**",
                        "/api/regions/**",
                        "/api/directions/**",
                        "/api/profils/**"
                    ).hasAuthority(AuthoritiesConstants.ADMIN)
                    .requestMatchers(
                        HttpMethod.DELETE,
                        "/api/gestions/**",
                        "/api/regions/**",
                        "/api/directions/**",
                        "/api/profils/**"
                    ).hasAuthority(AuthoritiesConstants.ADMIN)
                    .requestMatchers("/api/**").authenticated()
                    .requestMatchers("/v3/api-docs/**").hasAuthority(AuthoritiesConstants.ADMIN)
                    .requestMatchers("/management/health").permitAll()
                    .requestMatchers("/management/health/**").permitAll()
                    .requestMatchers("/management/info").permitAll()
                    .requestMatchers("/management/prometheus").permitAll()
                    .requestMatchers("/management/**").hasAuthority(AuthoritiesConstants.ADMIN)
            )
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(exceptions ->
                exceptions
                    .authenticationEntryPoint(new BearerTokenAuthenticationEntryPoint())
                    .accessDeniedHandler(new BearerTokenAccessDeniedHandler())
            )
            .oauth2ResourceServer(oauth2 -> oauth2.jwt(withDefaults()).bearerTokenResolver(resolveurJeton()));
        return http.build();
    }

    /**
     * Accepte le jeton en parametre d'adresse, en plus de l'en-tete {@code Authorization}.
     *
     * <p>C'est la seule facon d'authentifier l'ouverture du canal d'avis : le navigateur ne
     * laisse poser aucun en-tete sur une poignee de main SockJS ou WebSocket. Le jeton n'y est
     * accepte que pour ce point d'entree - partout ailleurs, un jeton dans l'adresse finirait
     * dans les journaux du serveur, dans l'historique du navigateur et dans le referent envoye
     * aux sites tiers.
     */
    private BearerTokenResolver resolveurJeton() {
        DefaultBearerTokenResolver parEnTete = new DefaultBearerTokenResolver();
        DefaultBearerTokenResolver parAdresse = new DefaultBearerTokenResolver();
        parAdresse.setAllowUriQueryParameter(true);
        return requete -> {
            String chemin = requete.getRequestURI();
            if (chemin != null && chemin.startsWith(WebsocketConfiguration.POINT_ENTREE)) {
                return parAdresse.resolve(requete);
            }
            return parEnTete.resolve(requete);
        };
    }
}
