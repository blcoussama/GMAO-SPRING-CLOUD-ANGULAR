package ma.gmao.stock.controller;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import java.util.List;
import java.util.Map;

import ma.gmao.stock.config.RolesKeycloakConverter;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** Jetons Keycloak simulés pour les tests d'API. */
final class Jetons {

    static final String UTILISATEUR = "11111111-2222-3333-4444-555555555555";

    private Jetons() {
    }

    /** Jeton d'un utilisateur portant ce rôle, lu par le même convertisseur qu'en production. */
    static RequestPostProcessor role(String role) {
        return jwt()
                .jwt(jeton -> jeton.subject(UTILISATEUR).claim("realm_access", Map.of("roles", List.of(role))))
                .authorities(new RolesKeycloakConverter());
    }
}
