package ma.gmao.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.test.web.reactive.server.WebTestClient;

/** Vérifie que la documentation des API est lisible sans jeton et contient tous les contrats. */
@SpringBootTest
@AutoConfigureWebTestClient
class DocumentationApiTest {

    @Autowired
    private WebTestClient client;

    @ParameterizedTest
    @ValueSource(strings = {
            "/swagger-ui.html", "/webjars/swagger-ui/swagger-ui.css", "/webjars/swagger-ui/swagger-ui-bundle.js",
            "/webjars/swagger-ui/swagger-ui-standalone-preset.js"})
    void swaggerUi_estServiSansJeton(String fichier) {
        client.get().uri(fichier).exchange().expectStatus().isOk();
    }

    @Test
    void chaqueContratVersionne_estServiEtProposeDansLaPage() throws IOException {
        String page = lire("/swagger-ui.html");
        List<String> contrats;
        try (Stream<Path> fichiers = Files.list(Path.of("../../docs/contrats/openapi"))) {
            contrats = fichiers.map(f -> f.getFileName().toString()).toList();
        }
        assertThat(contrats).hasSize(7).allSatisfy(contrat -> {
            assertThat(lire("/contrats/" + contrat)).startsWith("openapi: 3.1");
            assertThat(page.toLowerCase()).contains("'" + contrat.replace("-service.yaml", "") + "'");
        });
    }

    private String lire(String chemin) {
        return client.get().uri(chemin).exchange().expectStatus().isOk()
                .expectBody(String.class).returnResult().getResponseBody();
    }
}
