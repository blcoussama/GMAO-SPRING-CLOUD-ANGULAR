package ma.gmao.batch.controller;

import static ma.gmao.batch.controller.Jetons.role;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

import ma.gmao.batch.calcul.Historique;
import ma.gmao.batch.client.EquipementClient;
import ma.gmao.batch.client.EquipementClient.CriticitePiece;
import ma.gmao.batch.client.StockClient;
import ma.gmao.batch.entity.ClasseAbc;
import ma.gmao.batch.entity.ConsommationMensuelle;
import ma.gmao.batch.entity.EtatDormance;
import ma.gmao.batch.entity.StatutExecution;
import ma.gmao.batch.messaging.MouvementConsommateur;
import ma.gmao.batch.messaging.Notifications;
import ma.gmao.batch.repository.ConsommationMensuelleRepository;
import ma.gmao.batch.repository.ExecutionCalculRepository;
import ma.gmao.batch.service.CalculMensuelService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.jdbc.JdbcTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Calcul complet avec Spring Batch sur une base H2 ; Stock et Equipement sont simulés. */
@SpringBootTest
@AutoConfigureMockMvc
class CalculMensuelTest {

    private static final YearMonth FIN = YearMonth.now(Historique.FUSEAU).minusMonths(1);
    private static final Instant IL_Y_A_DEUX_ANS = Instant.now().minusSeconds(2 * 365 * 86_400L);
    private static final Instant LE_MOIS_DERNIER = Instant.now().minusSeconds(20 * 86_400L);

    @Autowired
    private MockMvc mvc;
    @Autowired
    private MouvementConsommateur mouvements;
    @Autowired
    private ConsommationMensuelleRepository consommations;
    @Autowired
    private ExecutionCalculRepository executions;
    @Autowired
    private CalculMensuelService calcul;
    @Autowired
    private JdbcTemplate jdbc;
    @MockitoBean
    private StockClient stock;
    @MockitoBean
    private EquipementClient equipements;
    @MockitoSpyBean
    private Notifications notifications;

    @BeforeEach
    void preparer() {
        when(equipements.criticites()).thenReturn(List.of(new CriticitePiece(1L, 1), new CriticitePiece(3L, 1)));
        when(stock.enregistrer(any())).thenReturn(new StockClient.Bilan(5, 0, 1));
        when(stock.lister(anyInt(), anyInt())).thenAnswer(appel -> appel.getArgument(0).equals(0)
                ? pieces(piece(1, 80, 16, IL_Y_A_DEUX_ANS, LE_MOIS_DERNIER), piece(2, 2500, 10, IL_Y_A_DEUX_ANS, null),
                        piece(3, 9000, 30, IL_Y_A_DEUX_ANS, null))
                : pieces(piece(4, 50, 5, LE_MOIS_DERNIER, null), new StockClient.Piece(5L, BigDecimal.TEN, 5, 2,
                        EtatDormance.DORMANTE, IL_Y_A_DEUX_ANS, null)));
    }

    /** Ces tests valident de vraies transactions : les données sont retirées à la main. */
    @AfterEach
    void nettoyer() {
        JdbcTestUtils.deleteFromTables(jdbc, "resultat_classification", "donnees_piece", "execution_job",
                "execution_calcul", "consommation_mensuelle", "evenement_traite");
        jdbc.update("update parametre set valeur = '80' where cle = 'abc.limite-a'");
    }

    @Test
    void calcul_classeCalculeLesSeuilsEtEnvoieTout() throws Exception {
        for (int i = 0; i < 12; i++) {
            ConsommationMensuelle mois = new ConsommationMensuelle(1L, FIN.minusMonths(i));
            mois.sortir(List.of(13, 7, 13, 7, 13, 7, 13, 7, 14, 6, 14, 6).get(i), BigDecimal.valueOf(80));
            consommations.save(mois);
        }

        lancer().andExpect(status().isAccepted())
                .andExpect(jsonPath("$.statut").value("EN_COURS"))
                .andExpect(jsonPath("$.declenchement").value("MANUEL"))
                .andExpect(jsonPath("$.periode").value(FIN.toString()));
        attendreLaFin();

        ArgumentCaptor<StockClient.Resultats> envoi = ArgumentCaptor.forClass(StockClient.Resultats.class);
        verify(stock).enregistrer(envoi.capture());
        List<StockClient.Ligne> lignes = envoi.getValue().pieces();
        assertThat(lignes).extracting(StockClient.Ligne::etatDormance).containsExactly(EtatDormance.ACTIVE,
                EtatDormance.DORMANTE, EtatDormance.STRATEGIQUE, EtatDormance.ACTIVE, EtatDormance.DORMANTE);
        // Seule pièce consommée : 100 % du total, donc classe C ; z = 2,33
        assertThat(lignes.getFirst().classeAbc()).isEqualTo(ClasseAbc.C);
        assertThat(lignes.getFirst().stockMin()).isBetween(10, 12);
        assertThat(lignes.getFirst().stockMax()).isGreaterThan(lignes.getFirst().stockMin());
        // Pièce critique jamais sortie : au moins 1 ; pièce trop récente : seuils inchangés
        assertThat(lignes.get(2).stockMin()).isEqualTo(1);
        assertThat(lignes.get(3).stockMin()).isNull();

        // La pièce 5 était déjà dormante : seule la 2 est nouvelle
        mvc.perform(get("/api/batch/executions").with(role("ADMIN")))
                .andExpect(jsonPath("$.content[0].statut").value("REUSSIE"))
                .andExpect(jsonPath("$.content[0].nouvellesPiecesDormantes").value(1))
                .andExpect(jsonPath("$.content[0].jobs[*].nom", contains("classificationAbcJob",
                        "recalculSeuilsJob", "piecesDormantesJob", "envoiResultatsStock")))
                .andExpect(jsonPath("$.content[0].jobs[0].lus").value(5))
                .andExpect(jsonPath("$.content[0].jobs[1].ecrits").value(4));
        assertThat(JdbcTestUtils.countRowsInTable(jdbc, "donnees_piece")).isZero();
    }

    @Test
    void serviceArrete_garderLesSeuilsEtPrevenirLAdministrateur_puisRelancer() throws Exception {
        when(equipements.criticites()).thenThrow(new IllegalStateException("arrêté")).thenReturn(List.of());
        lancer();
        attendreLaFin();
        verify(stock, never()).enregistrer(any());
        verify(notifications).prevenir(any(), eq("CALCUL_MENSUEL_ECHEC"), any(),
                eq(true));
        mvc.perform(get("/api/batch/executions").with(role("ADMIN")))
                .andExpect(jsonPath("$.content[0].statut").value("ECHOUEE"))
                .andExpect(jsonPath("$.content[0].messageErreur").isNotEmpty());
        lancer().andExpect(status().isAccepted());
        attendreLaFin();
        assertThat(executions.findByStatut(StatutExecution.REUSSIE)).hasSize(1);
    }

    @Test
    void executionInterrompue_bloqueUnSecondLancement_jusquAuRedemarrage() throws Exception {
        jdbc.update("insert into execution_calcul (declenchement, periode, statut, en_cours, date_debut) "
                + "values ('PLANIFIE', '2026-11', 'EN_COURS', true, now())");
        lancer().andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CALCUL_DEJA_EN_COURS"));
        calcul.fermerExecutionsInterrompues();
        assertThat(executions.findByStatut(StatutExecution.ECHOUEE)).hasSize(1);
    }

    @Test
    void consommation_neCompteQueLesSortiesMoinsLesRetours() {
        mouvement("SORTIE_OT", 5, "2026-05-10T10:00:00Z");
        // 1er juin à 00 h 30 au Maroc (GMT+1 à cette date)
        mouvement("SORTIE_OT", 2, "2026-05-31T23:30:00Z");
        mouvement("RETOUR", 1, "2026-05-20T10:00:00Z");
        mouvement("MISE_AU_REBUT", 3, "2026-05-20T10:00:00Z");
        ConsommationMensuelle mai = consommations.findByPieceIdAndMois(7L, YearMonth.of(2026, 5)).orElseThrow();
        assertThat(mai.getQuantite()).isEqualTo(4);
        assertThat(mai.getNbSorties()).isEqualTo(1);
        assertThat(mai.getValeur()).isEqualByComparingTo("40");
        assertThat(consommations.findByPieceIdAndMois(7L, YearMonth.of(2026, 6)).orElseThrow().getQuantite())
                .isEqualTo(2);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "abc.limite-a | 96 | 400 | PARAMETRE_INVALIDE",
            "calcul.periode-mois | 1.5 | 400 | PARAMETRE_INVALIDE",
            "calcul.cron | tous les jours | 400 | PARAMETRE_INVALIDE",
            "matrice.z.1.A | -1 | 400 | PARAMETRE_INVALIDE",
            "inconnu | 1 | 404 | PARAMETRE_INCONNU"})
    void parametreInvalide_estRefuse(String cle, String valeur, int statut, String code) throws Exception {
        modifier("ADMIN", "abc.limite-a", "70", cle, valeur).andExpect(status().is(statut))
                .andExpect(jsonPath("$.code").value(code)).andExpect(jsonPath("$.details.cle").value(cle));
        // Tout ou rien : la première valeur, pourtant valide, n'est pas gardée
        assertThat(jdbc.queryForObject("select valeur from parametre where cle = 'abc.limite-a'", String.class))
                .isEqualTo("80");
    }

    @Test
    void parametres_seLisentEtSeModifient_selonLeRole() throws Exception {
        mvc.perform(get("/api/batch/parametres").with(role("MAGASINIER"))).andExpect(jsonPath("$", hasSize(18)));
        modifier("MAGASINIER", "abc.limite-a", "70", "abc.limite-b", "90").andExpect(status().isForbidden());
        modifier("ADMIN", "abc.limite-a", "70", "abc.limite-b", "95").andExpect(status().isOk());
        mvc.perform(get("/internal/parametres").with(role("SERVICE"))
                        .param("cle", "maintenance.delai-rappel-attente-heures"))
                .andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].valeur").value("24"));
    }

    @Test
    void lancementEtHistorique_sontReservesALAdministrateur() throws Exception {
        mvc.perform(post("/api/batch/calcul-mensuel/lancer").with(role("MAGASINIER")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/batch/executions").with(role("RESP_MAINTENANCE"))).andExpect(status().isForbidden());
    }

    private ResultActions lancer() throws Exception {
        return mvc.perform(post("/api/batch/calcul-mensuel/lancer").with(role("ADMIN")));
    }

    private void attendreLaFin() throws InterruptedException {
        for (int i = 0; i < 200 && executions.existsByStatut(StatutExecution.EN_COURS); i++) {
            Thread.sleep(100);
        }
        assertThat(executions.existsByStatut(StatutExecution.EN_COURS)).isFalse();
        Thread.sleep(200);
    }

    private ResultActions modifier(String role, String cle1, String valeur1, String cle2, String valeur2)
            throws Exception {
        return mvc.perform(put("/api/batch/parametres").with(role(role)).contentType(MediaType.APPLICATION_JSON)
                .content("[{\"cle\": \"%s\", \"valeur\": \"%s\"}, {\"cle\": \"%s\", \"valeur\": \"%s\"}]"
                        .formatted(cle1, valeur1, cle2, valeur2)));
    }

    private void mouvement(String type, int quantite, String date) {
        mouvements.recevoir("""
                {"eventId": "%s", "type": "MouvementEnregistre", "occurredAt": "%s", "source": "stock-service",
                 "payload": {"mouvementId": 1, "pieceId": 7, "typeMouvement": "%s", "quantite": %d, "variation": 0,
                             "quantitePhysiqueApres": 0, "prixUnitaire": 10, "date": "%s"}}
                """.formatted(UUID.randomUUID(), date, type, quantite, date));
    }

    private static StockClient.Pieces pieces(StockClient.Piece... pieces) {
        return new StockClient.Pieces(List.of(pieces), new StockClient.Page(2));
    }

    private static StockClient.Piece piece(long id, int prix, int delai, Instant entree, Instant sortie) {
        return new StockClient.Piece(id, BigDecimal.valueOf(prix), delai, 3, EtatDormance.ACTIVE, entree, sortie);
    }
}
