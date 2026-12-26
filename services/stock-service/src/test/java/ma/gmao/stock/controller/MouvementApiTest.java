package ma.gmao.stock.controller;

import static ma.gmao.stock.controller.Jetons.UTILISATEUR;
import static ma.gmao.stock.controller.Jetons.role;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;

import ma.gmao.stock.entity.Mouvement;
import ma.gmao.stock.entity.Piece;
import ma.gmao.stock.entity.TypeMouvement;
import ma.gmao.stock.repository.MouvementRepository;
import ma.gmao.stock.repository.PieceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** API des mouvements, du contrôleur à la base H2 ; chaque test est annulé à la fin (transaction). */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class MouvementApiTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private PieceRepository pieces;
    @Autowired
    private MouvementRepository mouvements;

    private Piece roulement;
    private Piece courroie;

    /** Roulement : 5 comptés, puis 3 sortis pour l'OT 7 ; il en reste 2. Courroie : 4 comptées. */
    @BeforeEach
    void preparer() {
        roulement = pieces.save(piece("ROUL-6205"));
        courroie = pieces.save(piece("COUR-01"));
        mouvement(roulement, TypeMouvement.CORRECTION_INVENTAIRE, 5, null, "2026-01-05T10:00:00Z");
        // 11 janvier à 00 h 30 au Maroc
        mouvement(roulement, TypeMouvement.SORTIE_OT, -3, 7L, "2026-01-10T23:30:00Z");
        mouvement(courroie, TypeMouvement.CORRECTION_INVENTAIRE, 4, null, "2026-01-15T10:00:00Z");
    }

    @ParameterizedTest
    @ValueSource(strings = {"MAGASINIER", "ADMIN"})
    void correction_enregistreLEcartEtSonAuteur(String role) throws Exception {
        enregistrer(role, "CORRECTION_INVENTAIRE", "\"quantitePhysiqueComptee\": 6")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("CORRECTION_INVENTAIRE"))
                .andExpect(jsonPath("$.quantite").value(4))
                .andExpect(jsonPath("$.variation").value(4))
                .andExpect(jsonPath("$.quantitePhysiqueApres").value(6))
                .andExpect(jsonPath("$.utilisateurId").value(UTILISATEUR))
                .andExpect(jsonPath("$.date").isNotEmpty());
    }

    @Test
    void retour_estLimiteAuxSortiesMoinsLesRetoursDejaFaits() throws Exception {
        enregistrer("MAGASINIER", "RETOUR", "\"quantite\": 2, \"otId\": 7")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.otId").value(7))
                .andExpect(jsonPath("$.quantitePhysiqueApres").value(4));

        // 3 sorties, 2 déjà rendues : il n'en reste qu'une à rendre
        erreur(enregistrer("MAGASINIER", "RETOUR", "\"quantite\": 2, \"otId\": 7"),
                409, "RETOUR_SUPERIEUR_AUX_SORTIES");
        erreur(enregistrer("MAGASINIER", "RETOUR", "\"quantite\": 1, \"otId\": 8"),
                409, "RETOUR_SUPERIEUR_AUX_SORTIES");
    }

    @ParameterizedTest
    @ValueSource(strings = {"RETOUR_FOURNISSEUR", "MISE_AU_REBUT"})
    void retrait_estLimiteAuDisponible(String type) throws Exception {
        erreur(enregistrer("MAGASINIER", type, "\"quantite\": 3"), 409, "STOCK_INSUFFISANT");
        enregistrer("MAGASINIER", type, "\"quantite\": 2")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.variation").value(-2))
                .andExpect(jsonPath("$.quantitePhysiqueApres").value(0));
    }

    @Test
    void saisieInvalide_renvoie400() throws Exception {
        erreur(enregistrer("MAGASINIER", "CORRECTION_INVENTAIRE", "\"quantitePhysiqueComptee\": 2"),
                400, "VALIDATION_ECHOUEE").andExpect(jsonPath("$.details.quantitePhysiqueComptee").isNotEmpty());
        erreur(enregistrer("MAGASINIER", "RETOUR", "\"quantite\": 1"), 400, "VALIDATION_ECHOUEE")
                .andExpect(jsonPath("$.details.otId").isNotEmpty());
        erreur(enregistrer("MAGASINIER", "MISE_AU_REBUT", "\"quantite\": 0"), 400, "VALIDATION_ECHOUEE")
                .andExpect(jsonPath("$.details.quantite").isNotEmpty());
        erreur(enregistrer("MAGASINIER", "SORTIE_OT", "\"quantite\": 1"), 400, "TYPE_MOUVEMENT_INTERDIT");
        assertThat(mouvements.count()).isEqualTo(3);
    }

    @Test
    void quantiteDecimale_estRefuseeEtNonArrondie() throws Exception {
        erreur(enregistrer("MAGASINIER", "MISE_AU_REBUT", "\"quantite\": 1.5"), 400, "VALIDATION_ECHOUEE");
    }

    @ParameterizedTest
    @ValueSource(strings = {"TECHNICIEN", "RESP_MAINTENANCE", "SERVICE"})
    void saisie_parUnAutreRole_renvoie403(String role) throws Exception {
        erreur(enregistrer(role, "MISE_AU_REBUT", "\"quantite\": 1"), 403, "ACCES_REFUSE");
    }

    @ParameterizedTest
    @ValueSource(strings = {"TECHNICIEN", "RESP_MAINTENANCE", "MAGASINIER", "ADMIN"})
    void historique_parTousLesRoles_duPlusRecentAuPlusAncien(String role) throws Exception {
        mvc.perform(get("/api/mouvements").with(role(role)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].variation", contains(4, -3, 5)))
                .andExpect(jsonPath("$.page.size").value(20))
                .andExpect(jsonPath("$.page.totalElements").value(3));
    }

    @Test
    void historique_seFiltreParPieceOtEtType() throws Exception {
        String roulementId = roulement.getId().toString();
        variations("pieceId", roulementId).andExpect(jsonPath("$.content[*].variation", contains(-3, 5)));
        variations("otId", "7").andExpect(jsonPath("$.content[*].variation", contains(-3)));
        variations("type", "SORTIE_OT", "RETOUR").andExpect(jsonPath("$.content[*].variation", contains(-3)));
    }

    @Test
    void periode_compteDesJoursEntiersALHeureDuMaroc() throws Exception {
        variations("fin", "2026-01-10").andExpect(jsonPath("$.content[*].variation", contains(5)));
        variations("fin", "2026-01-11").andExpect(jsonPath("$.content[*].variation", contains(-3, 5)));
        variations("debut", "2026-01-11").andExpect(jsonPath("$.content[*].variation", contains(4, -3)));
    }

    @Test
    void fiche_donneLesDatesDesMouvements() throws Exception {
        mvc.perform(get("/api/pieces/{id}", roulement.getId()).with(role("TECHNICIEN")))
                .andExpect(jsonPath("$.datePremiereEntree").value("2026-01-05T10:00:00Z"))
                .andExpect(jsonPath("$.dateDerniereSortieOt").value("2026-01-10T23:30:00Z"));
        mvc.perform(get("/api/pieces/{id}", courroie.getId()).with(role("TECHNICIEN")))
                .andExpect(jsonPath("$.dateDerniereSortieOt").isEmpty());
    }

    private ResultActions variations(String filtre, String... valeurs) throws Exception {
        return mvc.perform(get("/api/mouvements").param(filtre, valeurs).with(role("TECHNICIEN")))
                .andExpect(status().isOk());
    }

    private ResultActions enregistrer(String role, String type, String champs) throws Exception {
        return mvc.perform(post("/api/mouvements").with(role(role)).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"type": "%s", "pieceId": %d, "motif": "Motif de test", %s}
                        """.formatted(type, roulement.getId(), champs)));
    }

    private static ResultActions erreur(ResultActions reponse, int statut, String code) throws Exception {
        return reponse.andExpect(status().is(statut))
                .andExpect(jsonPath("$.status").value(statut))
                .andExpect(jsonPath("$.code").value(code));
    }

    private void mouvement(Piece piece, TypeMouvement type, int variation, Long otId, String date) {
        piece.getStock().appliquer(variation);
        mouvements.save(new Mouvement(piece, type, variation, otId, "Préparation", "magasinier-1",
                Instant.parse(date)));
    }

    private static Piece piece(String reference) {
        return new Piece(reference, "Pièce de test", "pièce", BigDecimal.TEN, 1L, 5, 0, 10, "A-1");
    }
}
