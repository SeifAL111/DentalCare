package tn.esprit.dentalcare.gateway.security;

import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;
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
                        // Tout le reste : il suffit d'être authentifié (rôle user ou admin)
                        .anyExchange().authenticated())
                .oauth2ResourceServer(oauth -> oauth
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(new KeycloakRolesConverter())))
                .build();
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
