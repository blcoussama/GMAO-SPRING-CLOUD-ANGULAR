package ma.gmao.gateway;

import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.reactive.server.WebTestClient;

/**
 * Vérifie la sécurité de la Gateway sans Keycloak : jeton exigé, Actuator ouvert, CORS limité au front.
 * Le client de test est branché directement sur l'application, ce qui permet de simuler un jeton valide (mockJwt).
 */
@SpringBootTest
@AutoConfigureWebTestClient
class ApiGatewaySecuriteTest {

    private static final String ORIGINE_FRONT = "http://localhost:4200";

    @Autowired
    private WebTestClient clientApplication;

    private WebTestClient client;

    @BeforeEach
    void donnerUneAdresseComplete() {
        // Sans schéma ni hôte (chemin relatif), Spring juge l'origine CORS malformée et répond 403 :
        // on simule donc des requêtes adressées à la Gateway, http://localhost:8080
        client = clientApplication.mutate().baseUrl("http://localhost:8080").build();
    }

    @Test
    void requeteApi_sansJeton_renvoie401() {
        client.get().uri("/api/pieces").exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void sante_sansJeton_resteAccessible() {
        client.get().uri("/actuator/health").exchange()
                .expectStatus().isOk();
    }

    @Test
    void cheminInterne_avecJetonValide_nEstPasRoute() {
        client.mutateWith(mockJwt())
                .post().uri("/internal/reservations").exchange()
                .expectStatus().isNotFound();
    }

    @Test
    void preflightCors_depuisLeFront_estAcceptee() {
        client.options().uri("/api/pieces")
                .header(HttpHeaders.ORIGIN, ORIGINE_FRONT)
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization, Content-Type")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, ORIGINE_FRONT);
    }

    @Test
    void preflightCors_depuisUneAutreOrigine_estRefusee() {
        client.options().uri("/api/pieces")
                .header(HttpHeaders.ORIGIN, "http://site-inconnu.example")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                .exchange()
                .expectStatus().isForbidden()
                .expectHeader().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN);
    }
}
