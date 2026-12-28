package ma.gmao.equipement.controller;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import java.util.List;
import java.util.Map;

import ma.gmao.equipement.config.RolesKeycloakConverter;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** Jetons simulés pour les tests d'API. */
final class Jetons {

    private Jetons() {
    }

    /** Jeton de l'utilisateur « sub-ROLE », avec les rôles là où Keycloak les place. */
    static RequestPostProcessor role(String role) {
        return jwt()
                .jwt(jeton -> jeton.subject("sub-" + role).claim("realm_access", Map.of("roles", List.of(role))))
                .authorities(new RolesKeycloakConverter());
    }
}
