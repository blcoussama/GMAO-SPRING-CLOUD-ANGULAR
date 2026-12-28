package ma.gmao.batch.config;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

/** Jeton envoyé aux autres services : celui de l'utilisateur, ou celui du compte de service. */
@Component
public class Jetons {

    private static final String COMPTE_DE_SERVICE = "gmao-batch";

    private final OAuth2AuthorizedClientManager comptes;

    public Jetons(OAuth2AuthorizedClientManager comptes) {
        this.comptes = comptes;
    }

    /** Sans utilisateur connecté (calcul planifié ou lancé en arrière-plan), le compte de service est utilisé. */
    public String courant() {
        return SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken utilisateur
                ? utilisateur.getToken().getTokenValue()
                : duService();
    }

    /** Demandé à Keycloak, puis réutilisé jusqu'à son expiration. */
    public String duService() {
        OAuth2AuthorizedClient client = comptes.authorize(OAuth2AuthorizeRequest
                .withClientRegistrationId(COMPTE_DE_SERVICE).principal(COMPTE_DE_SERVICE).build());
        if (client == null) {
            throw new IllegalStateException("Aucun jeton obtenu pour le compte de service " + COMPTE_DE_SERVICE + ".");
        }
        return client.getAccessToken().getTokenValue();
    }
}
