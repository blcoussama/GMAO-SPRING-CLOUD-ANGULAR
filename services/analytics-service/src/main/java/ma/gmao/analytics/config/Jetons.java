package ma.gmao.analytics.config;

import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.stereotype.Component;

/** Jeton du compte de service : les copies lues dans les autres services sont communes à tous les utilisateurs. */
@Component
public class Jetons {

    private static final String COMPTE_DE_SERVICE = "gmao-analytics";

    private final OAuth2AuthorizedClientManager comptes;

    public Jetons(OAuth2AuthorizedClientManager comptes) {
        this.comptes = comptes;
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
