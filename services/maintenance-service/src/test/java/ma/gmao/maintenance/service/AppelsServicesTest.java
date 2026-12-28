package ma.gmao.maintenance.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import ma.gmao.maintenance.client.AnnuaireKeycloak;
import ma.gmao.maintenance.dto.DemandePiecesRequete;
import ma.gmao.maintenance.dto.DemandePiecesResultatDto;
import ma.gmao.maintenance.dto.DemandePiecesResultatDto.Etat;
import ma.gmao.maintenance.dto.PanneRequete;
import ma.gmao.maintenance.dto.TechnicienDto;
import ma.gmao.maintenance.entity.Gravite;
import ma.gmao.maintenance.entity.StatutOT;
import ma.gmao.maintenance.entity.OrdreTravail;
import ma.gmao.maintenance.repository.OrdreTravailRepository;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;

/** Vrais appels HTTP vers des services simulés : jeton transmis, nouveaux essais, repli et relance. */
@SpringBootTest
@Transactional
class AppelsServicesTest {

    private static final HttpServer SERVEUR = demarrer();
    private static final List<String> APPELS = new CopyOnWriteArrayList<>();
    private static volatile boolean stockArrete;

    @Autowired
    private PanneService pannes;
    @Autowired
    private OtService otService;
    @Autowired
    private DemandePiecesService demandes;
    @Autowired
    private AnnuaireKeycloak annuaire;
    @Autowired
    private OrdreTravailRepository ots;

    private final Utilisateur admin = new Utilisateur("id-admin", Set.of("ROLE_ADMIN"));

    @DynamicPropertySource
    static void adresses(DynamicPropertyRegistry reglages) {
        String adresse = "http://localhost:" + SERVEUR.getAddress().getPort();
        reglages.add("spring.cloud.openfeign.client.config.equipement-service.url", () -> adresse);
        reglages.add("spring.cloud.openfeign.client.config.stock-service.url", () -> adresse);
        reglages.add("spring.security.oauth2.client.provider.keycloak.token-uri", () -> adresse + "/token");
        reglages.add("gmao.keycloak.admin-url", () -> adresse + "/admin");
    }

    @BeforeEach
    void connecter() {
        APPELS.clear();
        stockArrete = false;
        Jwt jeton = Jwt.withTokenValue("jeton-utilisateur").header("alg", "none").subject("id-admin").build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jeton));
    }

    @AfterEach
    void deconnecter() {
        SecurityContextHolder.clearContext();
    }

    @AfterAll
    static void arreter() {
        SERVEUR.stop(0);
    }

    @Test
    void signalement_litLaCriticiteAvecLeJetonDeLUtilisateur() {
        assertThat(creerOt().getPriorite()).isEqualTo(1);
        assertThat(APPELS).containsExactly("GET /api/equipements/5 Bearer jeton-utilisateur");
    }

    @Test
    void demandeDePieces_quandStockArrete_essaie3FoisPuisEstRelanceeAvecLeCompteDeService() {
        OrdreTravail ot = otEnDiagnostic();
        APPELS.clear();
        stockArrete = true;

        DemandePiecesResultatDto resultat = demandes.demander(ot.getId(),
                new DemandePiecesRequete(List.of(new DemandePiecesRequete.Ligne(40L, 2))), admin);

        assertThat(resultat.etat()).isEqualTo(Etat.EN_ATTENTE_ENVOI);
        assertThat(APPELS).hasSize(3).containsOnly("POST /internal/reservations Bearer jeton-utilisateur");

        // Le Stock revient ; la tâche planifiée n'a pas d'utilisateur connecté
        stockArrete = false;
        APPELS.clear();
        SecurityContextHolder.clearContext();
        demandes.relancerCellesDAvant(Instant.now().plusSeconds(1));

        assertThat(APPELS).contains("POST /internal/reservations Bearer jeton-service");
        assertThat(ot.getStatut()).isEqualTo(StatutOT.EN_ATTENTE_PIECE);
        assertThat(ot.getBesoins().getFirst().getDemandeId()).isEqualTo(resultat.demandeId());

        APPELS.clear();
        demandes.relancerCellesDAvant(Instant.now().plusSeconds(1));
        assertThat(APPELS).isEmpty();
    }

    @Test
    void annuaire_neGardeQueLesTechniciens() {
        assertThat(annuaire.techniciens()).containsExactly(new TechnicienDto("u1", "ahmed", "Ahmed", "A."));
        assertThat(APPELS).contains("GET /admin/users Bearer jeton-service");
    }

    private OrdreTravail creerOt() {
        Long id = pannes.signaler(new PanneRequete(5L, "Fuite", Gravite.ELEVEE, true), false, "id-admin").ot().id();
        return ots.findById(id).orElseThrow();
    }

    private OrdreTravail otEnDiagnostic() {
        OrdreTravail ot = creerOt();
        ot.planifier(Set.of("u1"), null, "id-admin", Instant.now());
        ot.avancer(StatutOT.EN_DIAGNOSTIC, null, "id-admin", Instant.now());
        return ots.saveAndFlush(ot);
    }

    private static HttpServer demarrer() {
        try {
            HttpServer serveur = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            Map<String, String> reponses = Map.of(
                    "/token", "{\"access_token\": \"jeton-service\", \"token_type\": \"Bearer\", \"expires_in\": 300}",
                    "/api/equipements/5", "{\"id\": 5, \"code\": \"P-102\", \"criticite\": 2, \"statut\": \"EN_SERVICE\"}",
                    "/internal/reservations", """
                            {"demandeId": "00000000-0000-0000-0000-000000000001", "otId": 1, "complete": false,
                             "lignes": [{"reservationId": 9, "pieceId": 40, "quantiteDemandee": 2,
                                         "quantiteReservee": 1, "quantiteManquante": 1, "statut": "PARTIELLE"}]}""",
                    "/admin/users", """
                            [{"id": "u1", "username": "ahmed", "firstName": "Ahmed", "lastName": "A."},
                             {"id": "u2", "username": "samira", "firstName": "Samira", "lastName": "S."}]""",
                    "/admin/users/u1/role-mappings/realm", "[{\"name\": \"TECHNICIEN\"}]",
                    "/admin/users/u2/role-mappings/realm", "[{\"name\": \"RESP_MAINTENANCE\"}]");
            serveur.createContext("/", echange -> repondre(echange, reponses));
            serveur.start();
            return serveur;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void repondre(HttpExchange echange, Map<String, String> reponses) throws IOException {
        String chemin = echange.getRequestURI().getPath();
        if (!chemin.equals("/token")) {
            APPELS.add(echange.getRequestMethod() + " " + chemin + " "
                    + echange.getRequestHeaders().getFirst("Authorization"));
        }
        echange.getRequestBody().readAllBytes();
        if (stockArrete && chemin.startsWith("/internal")) {
            // Connexion coupée sans réponse
            echange.close();
            return;
        }
        byte[] corps = reponses.get(chemin).getBytes(StandardCharsets.UTF_8);
        echange.getResponseHeaders().set("Content-Type", "application/json");
        echange.sendResponseHeaders(200, corps.length);
        echange.getResponseBody().write(corps);
        echange.close();
    }
}
