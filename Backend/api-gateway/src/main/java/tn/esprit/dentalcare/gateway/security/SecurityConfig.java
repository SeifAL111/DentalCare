package tn.esprit.dentalcare.gateway.security;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.ReactiveAuthorizationManager;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.authorization.AuthorizationContext;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsConfigurationSource;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;

/**
 * Chapitre 8 — Sécurisation de l'API Gateway avec Keycloak (comme l'atelier).
 *
 * <p>La Gateway est le point d'entrée unique : elle vérifie le token JWT émis par Keycloak
 * (signature, émetteur, expiration) <b>avant</b> de router la requête vers un microservice.
 * <ul>
 *   <li>pas de token, ou token invalide/expiré → <b>401 Unauthorized</b> ;</li>
 *   <li>token valide mais rôle insuffisant (ex. DELETE sans le rôle admin) → <b>403 Forbidden</b>.</li>
 * </ul>
 * Les routes restent celles de {@code ApiGatewayApplication#gatewayRoutes}.
 */
@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    /** Mettre {@code dentalcare.security.enabled=false} pour une démo sans Keycloak. */
    @Value("${dentalcare.security.enabled:true}")
    private boolean securityEnabled;

    @Value("${dentalcare.cors.allowed-origins:http://localhost:4200}")
    private List<String> allowedOrigins;

    @Bean
    public SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http) {
        http.csrf(ServerHttpSecurity.CsrfSpec::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource()));

        if (!securityEnabled) {
            return http.authorizeExchange(exchange -> exchange.anyExchange().permitAll()).build();
        }

        return http
                .authorizeExchange(exchange -> exchange
                        // Pré-requêtes CORS du front-end
                        .pathMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        // Infrastructure et documentation : publiques
                        .pathMatchers("/eureka/**", "/actuator/health/**", "/actuator/info").permitAll()
                        .pathMatchers("/swagger-ui.html", "/swagger-ui/**", "/webjars/**",
                                "/v3/api-docs/**").permitAll()
                        // Les routes /docs/<service>/** mènent à TOUTES les URL du service : seule sa
                        // documentation est publique, le reste est refusé (sinon /api/** sans token)
                        .pathMatchers(HttpMethod.GET, "/docs/*/api-docs").permitAll()
                        .pathMatchers("/docs/**").denyAll()
                        // Règle par méthode : supprimer est réservé au rôle admin
                        .pathMatchers(HttpMethod.DELETE, "/api/**").hasRole("admin")
                        // Laboratoire : l'équipe de la clinique et le prothésiste
                        .pathMatchers("/api/laboratoires/**", "/api/protheses/**").access(sauf("patient"))
                        // Un patient lit ses plans, rendez-vous et messages (le service vérifie que ce sont les siens)
                        .pathMatchers(HttpMethod.GET, "/api/plans", "/api/rdv", "/api/notifications").access(sauf("prothesiste"))
                        // Un patient accepte son devis (plan-traitement vérifie que le plan est le sien)
                        .pathMatchers(HttpMethod.PATCH, "/api/plans/*/accepter").access(sauf("prothesiste"))
                        // Le reste de l'API : l'équipe de la clinique (dentiste, assistant, user, admin)
                        .pathMatchers("/api/**").access(sauf("patient", "prothesiste"))
                        .anyExchange().authenticated())
                .oauth2ResourceServer(oauth -> oauth
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(new KeycloakRolesConverter())))
                .build();
    }

    /** Connecté, et sans aucun de ces rôles. */
    private static ReactiveAuthorizationManager<AuthorizationContext> sauf(String... roles) {
        Set<String> interdits = Arrays.stream(roles).map(role -> "ROLE_" + role).collect(Collectors.toSet());
        return (auth, demande) -> auth.filter(Authentication::isAuthenticated)
                .map(a -> new AuthorizationDecision(
                        a.getAuthorities().stream().noneMatch(role -> interdits.contains(role.getAuthority()))));
    }

    /** CORS géré une seule fois, à la Gateway, pour le front-end Angular. */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(allowedOrigins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        config.setExposedHeaders(List.of("Location"));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
