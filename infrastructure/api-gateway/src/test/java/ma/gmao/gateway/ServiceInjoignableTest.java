package ma.gmao.gateway;

import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.test.web.reactive.server.WebTestClient;

/** Un service encore dans l'annuaire mais arrêté : rien n'écoute sur le port 1. */
@SpringBootTest(properties = {
        "spring.cloud.gateway.server.webflux.routes[0].id=stock-service",
        "spring.cloud.gateway.server.webflux.routes[0].uri=http://localhost:1",
        "spring.cloud.gateway.server.webflux.routes[0].predicates[0]=Path=/api/pieces/**"})
@AutoConfigureWebTestClient
class ServiceInjoignableTest {

    @Autowired
    private WebTestClient client;

    @Test
    void serviceArrete_repond503() {
        client.mutateWith(mockJwt()).get().uri("/api/pieces").exchange().expectStatus().isEqualTo(503);
    }
}
