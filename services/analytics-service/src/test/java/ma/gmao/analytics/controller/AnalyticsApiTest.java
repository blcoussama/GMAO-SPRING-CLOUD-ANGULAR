package ma.gmao.analytics.controller;

import static ma.gmao.analytics.controller.Jetons.role;
import static ma.gmao.analytics.controller.Jetons.utilisateur;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

import ma.gmao.analytics.client.EquipementClient;
import ma.gmao.analytics.client.StockClient;
import ma.gmao.analytics.messaging.FaitsConsommateur;
import ma.gmao.analytics.repository.FaitAchatRepository;
import ma.gmao.analytics.service.ReferentielService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** Des événements aux indicateurs ; Equipement et Stock sont simulés. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AnalyticsApiTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private FaitsConsommateur faits;
    @Autowired
    private FaitAchatRepository achats;
    @Autowired
    private ReferentielService referentiel;
    @MockitoBean
    private EquipementClient equipements;
    @MockitoBean
    private StockClient stock;

    @BeforeEach
    void preparer() {
        ReflectionTestUtils.setField(referentiel, "equipementsLus", Instant.MIN);
        ReflectionTestUtils.setField(referentiel, "piecesLues", Instant.MIN);
        when(equipements.lister(anyInt(), anyInt())).thenReturn(new EquipementClient.Equipements(List.of(
                new EquipementClient.Equipement(102L, "P-102", "Pompe", 1L, "Pompage", "EN_SERVICE"),
                new EquipementClient.Equipement(103L, "P-103", "Pompe de secours", 1L, "Pompage", "EN_SERVICE"),
                new EquipementClient.Equipement(201L, "C-201", "Convoyeur", 2L, "Convoyage", "EN_SERVICE"),
                new EquipementClient.Equipement(9L, "X", "Ancien", 1L, "Pompage", "ARCHIVE")),
                new EquipementClient.Page(1)));
        when(stock.lister(anyInt(), anyInt())).thenReturn(new StockClient.Pieces(List.of(
                piece(1, "A", 1, "ACTIVE", 1000), piece(2, "C", 3, "DORMANTE", 7500), piece(3, "C", 1, "ACTIVE", 20)),
                new StockClient.Page(1)));
    }

    /** Signalé à 8 h, diagnostic à 9 h, attente de 9 h 15 à 10 h 20 le surlendemain, terminé 1 h 40 plus tard. */
    @Test
    void tempsArret_seDecomposeEnQuatreEtapes_dontLaSommeEstLeTotal() throws Exception {
        creer(1, 102, true, "2026-12-14T08:00:00Z");
        statut(1, "PLANIFIE", "2026-12-14T08:10:00Z");
        statut(1, "EN_DIAGNOSTIC", "2026-12-14T09:00:00Z");
        statut(1, "EN_ATTENTE_PIECE", "2026-12-14T09:15:00Z");
        statut(1, "EN_REPARATION", "2026-12-16T10:20:00Z");
        statut(1, "TERMINE", "2026-12-16T12:00:00Z");

        tempsArret("RESP_MAINTENANCE", "EQUIPEMENT").andExpect(status().isOk())
                .andExpect(jsonPath("$.ots[0].priseEnChargeMinutes").value(60))
                .andExpect(jsonPath("$.ots[0].diagnosticMinutes").value(15))
                .andExpect(jsonPath("$.ots[0].attentePieceMinutes").value(2945))
                .andExpect(jsonPath("$.ots[0].reparationMinutes").value(100))
                .andExpect(jsonPath("$.ots[0].totalMinutes").value(3120))
                .andExpect(jsonPath("$.ots[0].termine").value(true))
                .andExpect(jsonPath("$.groupes[0].libelle").value("P-102 — Pompe"))
                .andExpect(jsonPath("$.global.partAttentePiece").value(2945.0 / 3120))
                .andExpect(jsonPath("$.global.mttrMinutes").value(3120));
    }

    /** 2 pannes de 10 h en 30 jours : MTTR 10 h, MTBF 350 h pour la pompe. */
    @Test
    void mttrEtMtbf_suiventLExemple_etSeMultiplientParLeNombreDEquipements() throws Exception {
        for (int ot = 1; ot <= 2; ot++) {
            creer(ot, 102, true, "2026-11-0" + ot + "T08:00:00Z");
            statut(ot, "TERMINE", "2026-11-0" + ot + "T18:00:00Z");
        }
        String periode = "/api/analytics/temps-arret?debut=2026-11-01&fin=2026-11-30&regroupement=";
        mvc.perform(get(periode + "EQUIPEMENT").with(role("ADMIN")))
                .andExpect(jsonPath("$.groupes[0].mttrMinutes").value(600))
                .andExpect(jsonPath("$.groupes[0].mtbfMinutes").value(350 * 60));
        // Atelier de pompage : 2 équipements en service, l'archivé ne compte pas
        mvc.perform(get(periode + "ATELIER").with(role("ADMIN")))
                .andExpect(jsonPath("$.groupes[0].libelle").value("Pompage"))
                .andExpect(jsonPath("$.groupes[0].mtbfMinutes").value((2 * 720 - 20) / 2 * 60));
        mvc.perform(get(periode + "TRIMESTRE").with(role("ADMIN")))
                .andExpect(jsonPath("$.groupes[*].cle", contains("2026-T4")));
        mvc.perform(get(periode + "MOIS&equipementId=201").with(role("ADMIN")))
                .andExpect(jsonPath("$.groupes", hasSize(0)))
                .andExpect(jsonPath("$.global.mttrMinutes").isEmpty());
    }

    @Test
    void panneSansArret_otAnnuleOuHorsPeriode_neComptentPas() throws Exception {
        creer(1, 102, false, "2026-12-14T08:00:00Z");
        creer(2, 102, true, "2026-12-14T08:00:00Z");
        envoyerOt("OtAnnule", "{\"otId\": 2}");
        creer(3, 102, true, "2026-10-14T08:00:00Z");
        tempsArret("ADMIN", "MOIS").andExpect(jsonPath("$.global.nbPannesAvecArret").value(0))
                .andExpect(jsonPath("$.global.partAttentePiece").isEmpty());
    }

    /** Un OT préventif (arrêt prévu) n'est pas une panne. */
    @Test
    void otPreventif_neComptePasDansLesArrets() throws Exception {
        envoyerOt("OtCree", "{\"otId\": 1, \"type\": \"PREVENTIF\", \"equipementId\": 102, \"avecArret\": false, "
                + "\"dateDeclaration\": null, \"dateCreation\": \"2026-12-14T08:00:00Z\", "
                + "\"technicienIds\": [\"ahmed\"]}");
        statut(1, "TERMINE", "2026-12-14T12:00:00Z");
        tempsArret("ADMIN", "MOIS").andExpect(jsonPath("$.global.nbPannesAvecArret").value(0));
    }

    @Test
    void exportCsv_estLisibleParUnTableurFrancais() throws Exception {
        when(equipements.lister(anyInt(), anyInt())).thenReturn(new EquipementClient.Equipements(List.of(
                new EquipementClient.Equipement(102L, "=P-102", "Pompe \"A\"; secours", 1L, "Pompage", "EN_SERVICE")),
                new EquipementClient.Page(1)));
        creer(1, 102, true, "2026-12-14T08:00:00Z");
        statut(1, "TERMINE", "2026-12-14T09:30:00Z");
        byte[] fichier = exporter("temps-arret", "CSV", "2026-12-01", "2026-12-31", "RESP_MAINTENANCE")
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"temps-arret-2026-12-01-2026-12-31.csv\""))
                .andReturn().getResponse().getContentAsByteArray();
        // Marque UTF-8, virgule décimale, guillemets doublés, et aucune formule exécutable
        assertThat(new String(fichier, StandardCharsets.UTF_8)).startsWith("\ufeffTemps d'arrêt;Du 01/12/2026")
                .contains("Temps d'arrêt total (h);1,5\r\n")
                .contains("\"'=P-102 — Pompe \"\"A\"\"; secours\";1;1,5;");
    }

    @Test
    void exportPdf_contientLesIndicateursDuStock() throws Exception {
        mouvement(1, "ENTREE", 10, 10, "2026-12-05T10:00:00Z");
        byte[] fichier = exporter("stock", "PDF", "2026-11", "2026-12", "MAGASINIER").andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andReturn().getResponse().getContentAsByteArray();
        try (PdfReader pdf = new PdfReader(fichier)) {
            assertThat(new PdfTextExtractor(pdf).getTextFromPage(1)).contains("Indicateurs du stock", "2026-12",
                    "Valeur immobilisée (DH)");
        }
    }

    @Test
    void export_respecteLesDroitsEtLaPeriode() throws Exception {
        exporter("temps-arret", "CSV", "2026-12-01", "2026-12-31", "MAGASINIER").andExpect(status().isForbidden());
        exporter("stock", "PDF", "2026-11", "2026-12", "TECHNICIEN").andExpect(status().isForbidden());
        exporter("stock", "WORD", "2026-11", "2026-12", "ADMIN").andExpect(status().isBadRequest());
        exporter("temps-arret", "CSV", "2026-12-31", "2026-12-01", "ADMIN").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PERIODE_INVALIDE"));
    }

    private ResultActions exporter(String indicateurs, String format, String debut, String fin, String role)
            throws Exception {
        return mvc.perform(get("/api/analytics/" + indicateurs + "/export").param("format", format)
                .param("debut", debut).param("fin", fin).with(role(role)));
    }

    @Test
    void technicien_neVoitQueSesOt() throws Exception {
        creer(1, 102, true, "2026-12-14T08:00:00Z");
        creer(2, 201, true, "2026-12-15T08:00:00Z");
        envoyerOt("OtAffectationModifiee", "{\"otId\": 2, \"technicienIds\": [\"ahmed\"], \"auteurId\": \"x\"}");
        mvc.perform(get("/api/analytics/temps-arret").param("debut", "2026-12-01").param("fin", "2026-12-31")
                        .with(utilisateur("ahmed", "TECHNICIEN")))
                .andExpect(jsonPath("$.ots[*].otId", contains(2)))
                .andExpect(jsonPath("$.ots[0].termine").value(false));
    }

    @Test
    void stock_compteDemandesRupturesConsommationEtValeur() throws Exception {
        mouvement(1, "ENTREE", 10, 10, "2026-10-05T10:00:00Z");
        mouvement(1, "SORTIE_OT", 4, 6, "2026-12-05T10:00:00Z");
        mouvement(1, "RETOUR", 1, 7, "2026-12-06T10:00:00Z");
        reservation("DEMANDE", 0);
        reservation("DEMANDE", 2);
        reservation("RECEPTION", 1);

        mvc.perform(get("/api/analytics/stock?debut=2026-11&fin=2026-12").with(role("MAGASINIER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valeurStock").value(8520))
                .andExpect(jsonPath("$.valeurImmobilisee").value(7500))
                .andExpect(jsonPath("$.nbDemandes").value(2))
                .andExpect(jsonPath("$.nbRuptures").value(1))
                .andExpect(jsonPath("$.tauxServiceReel").value(0.5))
                .andExpect(jsonPath("$.repartitionAbc[2].nbPieces").value(2))
                .andExpect(jsonPath("$.matrice", hasSize(9)))
                .andExpect(jsonPath("$.matrice[2].valeurStock").value(20))
                // Novembre sans mouvement garde la valeur d'octobre
                .andExpect(jsonPath("$.parMois[0].valeurStock").value(100))
                .andExpect(jsonPath("$.parMois[1].valeurStock").value(70))
                .andExpect(jsonPath("$.parMois[1].quantiteConsommee").value(3))
                .andExpect(jsonPath("$.donneesAJour").value(true));
    }

    @Test
    void stockArrete_utiliseLesDernieresValeurs() throws Exception {
        String chemin = "/api/analytics/stock?debut=2026-12&fin=2026-12";
        mvc.perform(get(chemin).with(role("ADMIN"))).andExpect(jsonPath("$.donneesAJour").value(true));
        ReflectionTestUtils.setField(referentiel, "piecesLues", Instant.MIN);
        when(stock.lister(anyInt(), anyInt())).thenThrow(new IllegalStateException("arrêté"));
        mvc.perform(get(chemin).with(role("ADMIN"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.valeurStock").value(8520))
                .andExpect(jsonPath("$.donneesAJour").value(false));
    }

    @Test
    void achats_sontCumulesParMois() {
        faits.recevoirAchat(message("AlerteReappro", "{\"pieceId\": 1, \"quantiteProposee\": 4}"));
        faits.recevoirAchat(message("CommandeEnvoyee", "{\"pieceId\": 1, \"quantite\": 4}"));
        faits.recevoirAchat(message("ReceptionEnregistree", "{\"pieceId\": 1, \"quantiteRecue\": 3}"));
        assertThat(achats.findByPieceIdAndMois(1L, YearMonth.of(2026, 12))).hasValueSatisfying(fait -> {
            assertThat(fait.getNbAlertes()).isEqualTo(1);
            assertThat(fait.getQuantiteCommandee()).isEqualTo(4);
            assertThat(fait.getQuantiteRecue()).isEqualTo(3);
        });
    }

    @Test
    void periodeInvalideEtDroits_sontControles() throws Exception {
        mvc.perform(get("/api/analytics/temps-arret?debut=2026-12-31&fin=2026-12-01").with(role("ADMIN")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("PERIODE_INVALIDE"));
        mvc.perform(get("/api/analytics/stock?debut=2026-12&fin=2026-11").with(role("ADMIN")))
                .andExpect(jsonPath("$.code").value("PERIODE_INVALIDE"));
        mvc.perform(get("/api/analytics/temps-arret?debut=2026-12-01&fin=2026-12-31").with(role("MAGASINIER")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/analytics/stock?debut=2026-12&fin=2026-12").with(role("TECHNICIEN")))
                .andExpect(status().isForbidden());
    }

    private ResultActions tempsArret(String role, String regroupement) throws Exception {
        return mvc.perform(get("/api/analytics/temps-arret").param("debut", "2026-12-01").param("fin", "2026-12-31")
                .param("regroupement", regroupement).with(role(role)));
    }

    private void creer(long otId, long equipementId, boolean avecArret, String date) {
        envoyerOt("OtCree", """
                {"otId": %d, "type": "CORRECTIF", "equipementId": %d, "avecArret": %b, "dateDeclaration": "%s",
                 "dateCreation": "%s", "statut": "CREE", "technicienIds": []}"""
                .formatted(otId, equipementId, avecArret, date, date));
    }

    private void statut(long otId, String statut, String date) {
        envoyerOt("OtStatutModifie", "{\"otId\": %d, \"nouveauStatut\": \"%s\", \"dateChangement\": \"%s\"}"
                .formatted(otId, statut, date));
    }

    private void envoyerOt(String type, String contenu) {
        faits.recevoirOt(message(type, contenu));
    }

    private void mouvement(long pieceId, String type, int quantite, int apres, String date) {
        faits.recevoirMouvement(message("MouvementEnregistre", """
                {"pieceId": %d, "typeMouvement": "%s", "quantite": %d, "variation": 0, "quantitePhysiqueApres": %d,
                 "prixUnitaire": 10, "date": "%s"}""".formatted(pieceId, type, quantite, apres, date)));
    }

    private void reservation(String cause, int manque) {
        faits.recevoirReservation(message(manque > 0 ? "ReservationPartielle" : "ReservationComplete",
                "{\"otId\": 1, \"cause\": \"%s\", \"lignes\": [{\"pieceId\": 1, \"quantiteManquante\": %d}]}"
                        .formatted(cause, manque)));
    }

    private static String message(String type, String contenu) {
        return """
                {"eventId": "%s", "type": "%s", "occurredAt": "2026-12-16T10:00:00Z", "source": "test", "payload": %s}
                """.formatted(UUID.randomUUID(), type, contenu);
    }

    private static StockClient.Piece piece(long id, String classe, int criticite, String etat, int valeur) {
        return new StockClient.Piece(id, classe, criticite, etat, BigDecimal.valueOf(valeur));
    }
}
