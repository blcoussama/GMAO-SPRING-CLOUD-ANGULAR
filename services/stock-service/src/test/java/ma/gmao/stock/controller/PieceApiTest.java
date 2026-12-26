package ma.gmao.stock.controller;

import static ma.gmao.stock.controller.Jetons.UTILISATEUR;
import static ma.gmao.stock.controller.Jetons.role;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;

import ma.gmao.stock.entity.ClasseAbc;
import ma.gmao.stock.entity.EtatDormance;
import ma.gmao.stock.entity.Piece;
import ma.gmao.stock.entity.TypeMouvement;
import ma.gmao.stock.repository.DecisionDormanceRepository;
import ma.gmao.stock.repository.MouvementRepository;
import ma.gmao.stock.repository.PieceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/** API des pièces, du contrôleur à la base H2 ; chaque test est annulé à la fin (transaction). */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PieceApiTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private PieceRepository pieces;
    @Autowired
    private MouvementRepository mouvements;
    @Autowired
    private DecisionDormanceRepository decisions;

    /** Classe A, criticité 1, active, 10 en stock pour un seuil min de 2. */
    private Piece roulement;
    /** Classe C, criticité 3, dormante, 3 en stock pour un seuil min de 3. */
    private Piece accouplement;

    @BeforeEach
    void preparer() {
        roulement = pieces.save(new Piece("ROUL-6205", "Roulement à billes", "pièce", new BigDecimal("45.50"), 1L, 5,
                2, 12, "A-03-2"));
        roulement.getStock().appliquer(10);
        ReflectionTestUtils.setField(roulement, "classeAbc", ClasseAbc.A);
        ReflectionTestUtils.setField(roulement, "criticite", 1);
        accouplement = pieces.save(new Piece("ACC-01", "Accouplement de moteur", "pièce", new BigDecimal("2500"), 1L,
                20, 3, 5, "C-02-1"));
        accouplement.getStock().appliquer(3);
        ReflectionTestUtils.setField(accouplement, "etatDormance", EtatDormance.DORMANTE);
    }

    @ParameterizedTest
    @ValueSource(strings = {"MAGASINIER", "ADMIN"})
    void creationEtModification_parUnGestionnaire(String role) throws Exception {
        mvc.perform(json(post("/api/pieces"), creation("COUR-01", "80.00")).with(role(role)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.reference").value("COUR-01"))
                .andExpect(jsonPath("$.criticite").value(3))
                .andExpect(jsonPath("$.classeAbc").value("C"))
                .andExpect(jsonPath("$.etatDormance").value("ACTIVE"))
                .andExpect(jsonPath("$.quantitePhysique").value(0))
                .andExpect(jsonPath("$.emplacements[0].emplacement").value("B-01-1"));
        mvc.perform(json(put("/api/pieces/{id}", roulement.getId()), modification("ROUL-6205-2RS")).with(role(role)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reference").value("ROUL-6205-2RS"))
                .andExpect(jsonPath("$.stockMin").value(2))
                .andExpect(jsonPath("$.quantitePhysique").value(10));
    }

    @ParameterizedTest
    @ValueSource(strings = {"TECHNICIEN", "RESP_MAINTENANCE", "SERVICE"})
    void gestion_parUnAutreRole_renvoie403(String role) throws Exception {
        for (var requete : List.of(
                json(post("/api/pieces"), creation("COUR-01", "80.00")),
                json(put("/api/pieces/{id}", roulement.getId()), modification("X")),
                json(post("/api/pieces/{id}/decision-dormance", accouplement.getId()), decision("CONSERVER", null)))) {
            erreur(mvc.perform(requete.with(role(role))), 403, "ACCES_REFUSE");
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"TECHNICIEN", "RESP_MAINTENANCE", "MAGASINIER", "ADMIN"})
    void consultation_parTousLesRoles(String role) throws Exception {
        mvc.perform(get("/api/pieces").with(role(role)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].reference", contains("ACC-01", "ROUL-6205")))
                .andExpect(jsonPath("$.page.size").value(20))
                .andExpect(jsonPath("$.page.totalElements").value(2));
        mvc.perform(get("/api/pieces/{id}", roulement.getId()).with(role(role)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantiteDisponible").value(10))
                .andExpect(jsonPath("$.valeurStock").value(455.0))
                .andExpect(jsonPath("$.sousSeuilMin").value(false));
    }

    @Test
    void compteDeService_litLaListeMaisPasLaFiche() throws Exception {
        mvc.perform(get("/api/pieces").with(role("SERVICE"))).andExpect(status().isOk());
        mvc.perform(get("/api/pieces/{id}", roulement.getId()).with(role("SERVICE")))
                .andExpect(status().isForbidden());
    }

    @Test
    void appelSansJeton_renvoie401() throws Exception {
        mvc.perform(get("/api/pieces")).andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @CsvSource({
            "recherche, roul, ROUL-6205", "recherche, MOTEUR, ACC-01", "classeAbc, A, ROUL-6205",
            "criticite, 3, ACC-01", "sousSeuilMin, true, ACC-01", "etatDormance, DORMANTE, ACC-01"})
    void filtre_neGardeQueLesPiecesConcernees(String filtre, String valeur, String reference) throws Exception {
        mvc.perform(get("/api/pieces").param(filtre, valeur).with(role("TECHNICIEN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].reference", contains(reference)));
    }

    @Test
    void filtreParIdentifiants_accepteUnParametreRepete() throws Exception {
        mvc.perform(get("/api/pieces").param("ids", roulement.getId().toString(), "999999").with(role("TECHNICIEN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].reference", contains("ROUL-6205")));
    }

    @ParameterizedTest
    @CsvSource({"criticite, 5", "classeAbc, Z", "etatDormance, INCONNU"})
    void filtreInvalide_renvoie400(String filtre, String valeur) throws Exception {
        erreur(mvc.perform(get("/api/pieces").param(filtre, valeur).with(role("ADMIN"))), 400, "VALIDATION_ECHOUEE")
                .andExpect(jsonPath("$.details." + filtre).isNotEmpty());
    }

    @Test
    void creationInvalide_donneUnMessageParChamp() throws Exception {
        erreur(mvc.perform(json(post("/api/pieces"), "{}").with(role("MAGASINIER"))), 400, "VALIDATION_ECHOUEE")
                .andExpect(jsonPath("$.details.length()").value(9))
                .andExpect(jsonPath("$.details.reference").value("La référence est obligatoire."));
        erreur(mvc.perform(json(post("/api/pieces"), creation("COUR-01", "80.005")).with(role("MAGASINIER"))),
                400, "VALIDATION_ECHOUEE")
                .andExpect(jsonPath("$.details.prixUnitaire").value("Le prix unitaire doit avoir au plus 2 décimales."));
    }

    @Test
    void referenceDejaUtilisee_renvoie409() throws Exception {
        erreur(mvc.perform(json(post("/api/pieces"), creation("ACC-01", "80.00")).with(role("MAGASINIER"))),
                409, "REFERENCE_DEJA_UTILISEE");
        erreur(mvc.perform(json(put("/api/pieces/{id}", roulement.getId()), modification("ACC-01"))
                .with(role("MAGASINIER"))), 409, "REFERENCE_DEJA_UTILISEE");
    }

    @Test
    void pieceInconnue_renvoie404() throws Exception {
        erreur(mvc.perform(get("/api/pieces/999999").with(role("ADMIN"))), 404, "PIECE_INTROUVABLE");
    }

    @Test
    void miseAuRebutDUnePieceDormante_creeLaDecisionEtSonMouvement() throws Exception {
        decider(accouplement, "MISE_AU_REBUT", 2)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.decision").value("MISE_AU_REBUT"))
                .andExpect(jsonPath("$.auteurId").value(UTILISATEUR))
                .andExpect(jsonPath("$.date").isNotEmpty())
                .andExpect(jsonPath("$.mouvementId").isNumber());

        assertThat(decisions.findByPieceIdOrderById(accouplement.getId())).hasSize(1);
        assertThat(mouvements.findAll()).singleElement().satisfies(mouvement -> {
            assertThat(mouvement.getType()).isEqualTo(TypeMouvement.MISE_AU_REBUT);
            assertThat(mouvement.getQuantitePhysiqueApres()).isEqualTo(1);
        });
    }

    @Test
    void nePlusRacheter_metLesSeuilsAZeroEtLesVerrouille() throws Exception {
        decider(accouplement, "NE_PLUS_RACHETER", null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.mouvementId").isEmpty());

        mvc.perform(get("/api/pieces/{id}", accouplement.getId()).with(role("MAGASINIER")))
                .andExpect(jsonPath("$.stockMin").value(0))
                .andExpect(jsonPath("$.stockMax").value(0))
                .andExpect(jsonPath("$.seuilsVerrouilles").value(true));
    }

    @Test
    void decisionRefusee_renvoieLeCodeDuContrat() throws Exception {
        erreur(decider(roulement, "CONSERVER", null), 409, "PIECE_NON_DORMANTE");
        erreur(decider(accouplement, "RETOUR_FOURNISSEUR", null), 400, "QUANTITE_OBLIGATOIRE");
        erreur(decider(accouplement, "RETOUR_FOURNISSEUR", 4), 409, "STOCK_INSUFFISANT");
        assertThat(decisions.count()).isZero();
    }

    private ResultActions decider(Piece piece, String decision, Integer quantite) throws Exception {
        return mvc.perform(json(post("/api/pieces/{id}/decision-dormance", piece.getId()), decision(decision, quantite))
                .with(role("MAGASINIER")));
    }

    private static ResultActions erreur(ResultActions reponse, int statut, String code) throws Exception {
        return reponse.andExpect(status().is(statut))
                .andExpect(jsonPath("$.status").value(statut))
                .andExpect(jsonPath("$.code").value(code))
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder requete, String corps) {
        return requete.contentType(MediaType.APPLICATION_JSON).content(corps);
    }

    private static String creation(String reference, String prix) {
        return """
                {"reference": "%s", "designation": "Courroie", "unite": "pièce", "prixUnitaire": %s,
                 "fournisseurId": 1, "delaiAppro": 7, "stockMin": 2, "stockMax": 4, "emplacement": "B-01-1"}
                """.formatted(reference, prix);
    }

    private static String modification(String reference) {
        return """
                {"reference": "%s", "designation": "Roulement étanche", "unite": "pièce", "prixUnitaire": 50,
                 "fournisseurId": 2, "delaiAppro": 10}
                """.formatted(reference);
    }

    private static String decision(String decision, Integer quantite) {
        return """
                {"decision": "%s", "motif": "Plus aucune machine ne l'utilise", "quantite": %s}
                """.formatted(decision, quantite);
    }
}
