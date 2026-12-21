package ma.gmao.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.client.RestTestClient;

/**
 * Démarre Config Server sur un port aléatoire et vérifie la configuration qu'il sert aux services.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
class ConfigServerApplicationTest {

    @Autowired
    private RestTestClient client;

    @Test
    void sante_quandConfigServerDemarre_repondUp() {
        client.get().uri("/actuator/health").exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.status").isEqualTo("UP");
    }

    @Test
    void configurationStockService_profilParDefaut_contientPortBaseEtReferencesNonResolues() {
        client.get().uri("/stock-service/default").exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.name").isEqualTo("stock-service")
                .jsonPath("$.propertySources[*].source['server.port']")
                .value(List.class, ports -> assertThat(ports).containsExactly(8083))
                .jsonPath("$.propertySources[*].source['gmao.hosts.postgres']")
                .value(List.class, hotes -> assertThat(hotes).containsExactly("localhost"))
                // Le mot de passe n'est jamais dans la configuration : seule la référence est servie
                .jsonPath("$.propertySources[*].source['spring.datasource.password']")
                .value(List.class, motsDePasse -> assertThat(motsDePasse).containsExactly("${DB_PASSWORD}"));
    }

    @Test
    void configurationStockService_profilDocker_remplaceLesHotesParLesConteneurs() {
        // application-docker.yml est servi avant application.yml : sa valeur l'emporte
        client.get().uri("/stock-service/docker").exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.propertySources[*].source['gmao.hosts.postgres']")
                .value(List.class, hotes -> assertThat(hotes).containsExactly("postgres", "localhost"));
    }
}
