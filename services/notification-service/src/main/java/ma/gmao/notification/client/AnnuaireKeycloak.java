package ma.gmao.notification.client;

import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** Utilisateurs, rôles et adresses e-mail lus dans Keycloak (droit view-users), gardés quelques minutes. */
@Component
public class AnnuaireKeycloak {

    private static final String COMPTE_DE_SERVICE = "gmao-notification";
    private static final Duration DUREE_CACHE = Duration.ofMinutes(5);
    private static final Duration DELAI = Duration.ofSeconds(2);

    private final RestClient keycloak;
    private final OAuth2AuthorizedClientManager comptes;

    private volatile Cache cache = new Cache(List.of(), Instant.MIN);

    public AnnuaireKeycloak(@Value("${gmao.keycloak.admin-url}") String adresse,
                            OAuth2AuthorizedClientManager comptes) {
        JdkClientHttpRequestFactory requetes = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(DELAI).build());
        requetes.setReadTimeout(DELAI);
        this.keycloak = RestClient.builder().baseUrl(adresse).requestFactory(requetes).build();
        this.comptes = comptes;
    }

    public record Utilisateur(String id, String email, Set<String> roles) {
    }

    /** Si Keycloak ne répond pas, l'erreur remonte : le message sera traité de nouveau, puis mis en file de rejet. */
    public List<Utilisateur> utilisateurs() {
        Cache actuel = cache;
        if (Instant.now().isBefore(actuel.expiration())) {
            return actuel.utilisateurs();
        }
        List<Utilisateur> utilisateurs = lire("/users?enabled=true&max=1000",
                new ParameterizedTypeReference<List<Compte>>() { }).stream()
                .map(compte -> new Utilisateur(compte.id(), compte.email(), roles(compte.id())))
                .toList();
        cache = new Cache(utilisateurs, Instant.now().plus(DUREE_CACHE));
        return utilisateurs;
    }

    private Set<String> roles(String compteId) {
        return lire("/users/" + compteId + "/role-mappings/realm", new ParameterizedTypeReference<List<Role>>() { })
                .stream().map(Role::name).collect(Collectors.toSet());
    }

    private <T> T lire(String chemin, ParameterizedTypeReference<T> type) {
        OAuth2AuthorizedClient client = comptes.authorize(OAuth2AuthorizeRequest
                .withClientRegistrationId(COMPTE_DE_SERVICE).principal(COMPTE_DE_SERVICE).build());
        if (client == null) {
            throw new IllegalStateException("Aucun jeton obtenu pour le compte de service " + COMPTE_DE_SERVICE + ".");
        }
        return keycloak.get().uri(chemin)
                .headers(entetes -> entetes.setBearerAuth(client.getAccessToken().getTokenValue()))
                .retrieve().body(type);
    }

    private record Cache(List<Utilisateur> utilisateurs, Instant expiration) {
    }

    private record Compte(String id, String email) {
    }

    private record Role(String name) {
    }
}
