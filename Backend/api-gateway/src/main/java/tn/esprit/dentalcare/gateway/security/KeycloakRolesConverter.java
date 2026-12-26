package tn.esprit.dentalcare.gateway.security;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import reactor.core.publisher.Mono;

/**
 * Lit les rôles que Keycloak écrit dans le token et les transforme en autorisations Spring
 * ({@code admin} → {@code ROLE_admin}).
 *
 * <p>Keycloak place les rôles du client dans {@code resource_access.<client>.roles}
 * et les rôles du realm dans {@code realm_access.roles}. Le token est signé : la Gateway lit
 * les rôles sans rappeler Keycloak.
 */
public class KeycloakRolesConverter implements Converter<Jwt, Mono<AbstractAuthenticationToken>> {

    static final String CLIENT_ID = "dentalcare-gateway";

    @Override
    public Mono<AbstractAuthenticationToken> convert(Jwt jwt) {
        List<GrantedAuthority> authorities = new ArrayList<>();
        roles(jwt.getClaimAsMap("realm_access")).forEach(r -> authorities.add(role(r)));

        Map<String, Object> resourceAccess = jwt.getClaimAsMap("resource_access");
        if (resourceAccess != null && resourceAccess.get(CLIENT_ID) instanceof Map<?, ?> client) {
            roles(client).forEach(r -> authorities.add(role(r)));
        }
        String username = jwt.getClaimAsString("preferred_username");
        return Mono.just(new JwtAuthenticationToken(jwt, authorities,
                username != null ? username : jwt.getSubject()));
    }

    private static Collection<String> roles(Map<?, ?> claim) {
        if (claim != null && claim.get("roles") instanceof Collection<?> roles) {
            return roles.stream().map(String::valueOf).toList();
        }
        return List.of();
    }

    private static GrantedAuthority role(String name) {
        return new SimpleGrantedAuthority("ROLE_" + name);
    }
}
