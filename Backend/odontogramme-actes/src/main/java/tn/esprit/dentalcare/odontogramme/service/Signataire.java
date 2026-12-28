package tn.esprit.dentalcare.odontogramme.service;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/**
 * Who signs an act, a correction or a prescription. A dentist always signs with their own Keycloak
 * account: the dentisteId of the request is ignored, so nobody can sign for a colleague.
 * An administrator is not a dentist and enters the name of the dentist in the request.
 */
final class Signataire {

    private Signataire() {
    }

    static String de(String dentisteIdDemande) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken jeton
                && auth.getAuthorities().stream().anyMatch(a -> "ROLE_dentiste".equals(a.getAuthority()))) {
            String compte = jeton.getToken().getClaimAsString("preferred_username");
            if (compte != null) {
                return compte;
            }
        }
        return dentisteIdDemande;
    }
}
