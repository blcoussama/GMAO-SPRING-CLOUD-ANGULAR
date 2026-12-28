package ma.gmao.notification.controller;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import java.util.List;
import java.util.Map;

import ma.gmao.notification.config.RolesKeycloakConverter;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** Jetons Keycloak simulés pour les tests d'API. */
final class Jetons {

    private Jetons() {
    }

    /** Jeton de l'utilisateur « sub-ROLE ». */
    static RequestPostProcessor role(String role) {
        return utilisateur("sub-" + role, role);
    }

    static RequestPostProcessor utilisateur(String id, String role) {
        return jwt()
                .jwt(jeton -> jeton.subject(id).claim("realm_access", Map.of("roles", List.of(role))))
                .authorities(new RolesKeycloakConverter());
    }
}
