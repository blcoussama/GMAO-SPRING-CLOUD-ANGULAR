package ma.gmao.maintenance.client;

import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;

import ma.gmao.maintenance.config.Jetons;
import ma.gmao.maintenance.dto.TechnicienDto;
import ma.gmao.maintenance.exception.MetierException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** Techniciens lus dans Keycloak avec le compte de service (droit view-users), gardés quelques minutes. */
@Component
public class AnnuaireKeycloak {

    private static final Logger log = LoggerFactory.getLogger(AnnuaireKeycloak.class);
    private static final Duration DUREE_CACHE = Duration.ofMinutes(5);
    private static final Duration DELAI = Duration.ofSeconds(2);

    private final RestClient keycloak;
    private final Jetons jetons;

    private volatile Cache cache = new Cache(List.of(), Instant.MIN);

    public AnnuaireKeycloak(@Value("${gmao.keycloak.admin-url}") String adresse, Jetons jetons) {
        JdkClientHttpRequestFactory requetes = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(DELAI).build());
        requetes.setReadTimeout(DELAI);
        this.keycloak = RestClient.builder().baseUrl(adresse).requestFactory(requetes).build();
        this.jetons = jetons;
    }

    public List<TechnicienDto> techniciens() {
        Cache actuel = cache;
        if (Instant.now().isBefore(actuel.expiration())) {
            return actuel.techniciens();
        }
        try {
            List<TechnicienDto> techniciens = lire("/users?enabled=true&max=1000",
                    new ParameterizedTypeReference<List<Compte>>() { }).stream()
                    .filter(compte -> estTechnicien(compte.id()))
                    .map(compte -> new TechnicienDto(compte.id(), compte.username(), compte.firstName(),
                            compte.lastName()))
                    .sorted(Comparator.comparing(TechnicienDto::username))
                    .toList();
            cache = new Cache(techniciens, Instant.now().plus(DUREE_CACHE));
            return techniciens;
        } catch (RuntimeException e) {
            log.warn("Annuaire Keycloak indisponible : {}", e.toString());
            throw MetierException.annuaireIndisponible();
        }
    }

    private boolean estTechnicien(String compteId) {
        return lire("/users/" + compteId + "/role-mappings/realm", new ParameterizedTypeReference<List<Role>>() { })
                .stream().anyMatch(role -> "TECHNICIEN".equals(role.name()));
    }

    private <T> T lire(String chemin, ParameterizedTypeReference<T> type) {
        return keycloak.get().uri(chemin).headers(entetes -> entetes.setBearerAuth(jetons.duService()))
                .retrieve().body(type);
    }

    private record Cache(List<TechnicienDto> techniciens, Instant expiration) {
    }

    private record Compte(String id, String username, String firstName, String lastName) {
    }

    private record Role(String name) {
    }
}
