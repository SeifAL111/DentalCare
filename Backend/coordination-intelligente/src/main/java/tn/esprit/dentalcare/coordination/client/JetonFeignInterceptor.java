package tn.esprit.dentalcare.coordination.client;

import feign.RequestInterceptor;
import feign.RequestTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.AuthorizedClientServiceOAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

/**
 * Ajoute un token à chaque appel OpenFeign, car le service appelé le vérifie aussi.
 * <ul>
 *   <li>un utilisateur est connecté : on transmet son token ;</li>
 *   <li>l'appel vient d'un message RabbitMQ ou d'une tâche planifiée : il n'y a pas d'utilisateur,
 *       on utilise le compte de service Keycloak (Client Credentials), sans aucun rôle.</li>
 * </ul>
 */
@Component
@ConditionalOnProperty(name = "dentalcare.feign.enabled", havingValue = "true", matchIfMissing = true)
public class JetonFeignInterceptor implements RequestInterceptor {

    private final OAuth2AuthorizedClientManager compteDeService;
    private final boolean securityEnabled;

    public JetonFeignInterceptor(
            ClientRegistrationRepository clients,
            OAuth2AuthorizedClientService jetons,
            @Value("${dentalcare.security.enabled:true}") boolean securityEnabled) {
        this.compteDeService = new AuthorizedClientServiceOAuth2AuthorizedClientManager(clients, jetons);
        this.securityEnabled = securityEnabled;
    }

    @Override
    public void apply(RequestTemplate requete) {
        if (securityEnabled) {
            requete.header(HttpHeaders.AUTHORIZATION, "Bearer " + jeton());
        }
    }

    private String jeton() {
        Authentication connecte = SecurityContextHolder.getContext().getAuthentication();
        if (connecte instanceof JwtAuthenticationToken utilisateur) {
            return utilisateur.getToken().getTokenValue();
        }
        // Spring garde ce token en mémoire et le redemande seulement quand il expire
        return compteDeService.authorize(OAuth2AuthorizeRequest.withClientRegistrationId("services")
                .principal("coordination-intelligente")
                .build()).getAccessToken().getTokenValue();
    }
}
