package tn.esprit.dentalcare.plantraitement.config;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authorization.AuthenticatedAuthorizationManager;
import org.springframework.security.authorization.AuthorityAuthorizationManager;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationManagers;
import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;

/**
 * Chapitre 8 — le microservice vérifie lui-même le token Keycloak, comme dans l'atelier.
 * La Gateway l'a déjà vérifié ; ici on protège aussi un appel direct au service.
 * <ul>
 *   <li>pas de token, ou token invalide/expiré → <b>401 Unauthorized</b> ;</li>
 *   <li>suppression ({@code @PreAuthorize}) sans le rôle admin → <b>403 Forbidden</b>.</li>
 * </ul>
 */
@Configuration
public class SecurityConfig {

    private static final String CLIENT_ID = "dentalcare-gateway";

    /** Active {@code @PreAuthorize}. Mettre {@code dentalcare.security.enabled=false} pour travailler sans Keycloak. */
    @Configuration
    @EnableMethodSecurity
    @ConditionalOnProperty(name = "dentalcare.security.enabled", havingValue = "true", matchIfMissing = true)
    static class SecuriteDesMethodes {
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            @Value("${dentalcare.security.enabled:true}") boolean securityEnabled,
            @Value("${spring.datasource.url:}") String urlBase) throws Exception {
        http.csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));

        // La console H2 (atelier) n'est ouverte que si la base est H2 ; elle s'affiche dans une frame
        boolean baseH2 = urlBase.startsWith("jdbc:h2:");
        if (baseH2) {
            http.headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()));
        }

        if (!securityEnabled) {
            return http.authorizeHttpRequests(auth -> auth.anyRequest().permitAll()).build();
        }

        return http
                .authorizeHttpRequests(auth -> {
                    // Santé et documentation : publiques (Eureka, Docker, portail Swagger de la Gateway)
                    auth.requestMatchers("/actuator/health/**", "/actuator/info").permitAll();
                    auth.requestMatchers("/api-docs/**", "/swagger-ui.html", "/swagger-ui/**").permitAll();
                    // Sans cette ligne, une erreur 404 ou 500 serait affichée comme une 401
                    auth.requestMatchers("/error").permitAll();
                    if (baseH2) {
                        auth.requestMatchers("/h2-console/**").permitAll();
                    }
                    // Un acte de soin est réservé au dentiste
                    auth.requestMatchers(HttpMethod.POST, "/api/plans/*/etapes/*/realiser").hasAnyRole("dentiste", "user", "admin");
                    auth.requestMatchers(HttpMethod.PATCH, "/api/plans/*/etapes/*/debloquer").hasAnyRole("dentiste", "user", "admin");
                    // Un patient lit seulement ses plans, un prothésiste ne lit que le laboratoire
                    auth.requestMatchers(HttpMethod.GET, "/api/plans")
                            .access(AuthorizationManagers.allOf(sauf("prothesiste"), SecurityConfig::patientChezLui));
                    // Un patient accepte aussi son devis (le contrôleur vérifie que le plan est le sien)
                    auth.requestMatchers(HttpMethod.PATCH, "/api/plans/*/accepter").access(sauf("prothesiste"));
                    // Le reste : l'équipe de la clinique et les autres services
                    auth.anyRequest().access(sauf("patient", "prothesiste"));
                })
                .oauth2ResourceServer(oauth -> oauth.jwt(jwt -> jwt.jwtAuthenticationConverter(rolesKeycloak())))
                .build();
    }

    /** Connecté, et sans aucun de ces rôles. Le compte de service des microservices n'a pas de rôle : il passe. */
    private static AuthorizationManager<RequestAuthorizationContext> sauf(String... roles) {
        return AuthorizationManagers.allOf(AuthenticatedAuthorizationManager.authenticated(),
                AuthorizationManagers.not(AuthorityAuthorizationManager.hasAnyRole(roles)));
    }

    /** Un patient doit demander ses propres données : {@code ?patientId=} est son nom d'utilisateur Keycloak. */
    private static AuthorizationResult patientChezLui(
            Supplier<? extends Authentication> auth, RequestAuthorizationContext demande) {
        boolean patient = auth.get().getAuthorities().stream().anyMatch(a -> "ROLE_patient".equals(a.getAuthority()));
        return new AuthorizationDecision(!patient || auth.get().getPrincipal() instanceof Jwt jwt
                && jwt.getClaimAsString("preferred_username") != null
                && jwt.getClaimAsString("preferred_username").equals(demande.getRequest().getParameter("patientId")));
    }

    /** Rôles du token : {@code resource_access.dentalcare-gateway.roles}, « admin » devient ROLE_admin. */
    private static JwtAuthenticationConverter rolesKeycloak() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(SecurityConfig::roles);
        return converter;
    }

    private static Collection<GrantedAuthority> roles(Jwt jwt) {
        Map<String, Object> acces = jwt.getClaimAsMap("resource_access");
        if (acces != null && acces.get(CLIENT_ID) instanceof Map<?, ?> client
                && client.get("roles") instanceof Collection<?> roles) {
            return roles.stream()
                    .<GrantedAuthority>map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                    .toList();
        }
        return List.of();
    }
}
