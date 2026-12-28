package ma.gmao.stock.controller;

import static ma.gmao.stock.controller.Jetons.role;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import ma.gmao.stock.entity.Mouvement;
import ma.gmao.stock.entity.Piece;
import ma.gmao.stock.entity.Reservation;
import ma.gmao.stock.entity.StatutReservation;
import ma.gmao.stock.entity.TypeMouvement;
import ma.gmao.stock.repository.MouvementRepository;
import ma.gmao.stock.repository.PieceRepository;
import ma.gmao.stock.repository.ReservationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** API des réservations, du contrôleur à la base H2 ; chaque test est annulé à la fin (transaction). */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ReservationApiTest {

    private static final Instant HIER = Instant.parse("2026-01-10T08:00:00Z");

    @Autowired
    private MockMvc mvc;
    @Autowired
    private PieceRepository pieces;
    @Autowired
    private ReservationRepository reservations;
    @Autowired
    private MouvementRepository mouvements;

    private Piece roulement;
    private Piece joint;

    /** 5 roulements et 10 joints en stock. */
    @BeforeEach
    void preparer() {
        roulement = piece("ROUL-6205", 5);
        joint = piece("JOINT-40", 10);
    }

    @Test
    void demande_quandStockSuffisant_estComplete() throws Exception {
        demander(UUID.randomUUID(), 1, 1, ligne(roulement, 2), ligne(joint, 4))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.complete").value(true))
                .andExpect(jsonPath("$.lignes", hasSize(2)))
                .andExpect(jsonPath("$.lignes[0].quantiteReservee").value(2))
                .andExpect(jsonPath("$.lignes[0].statut").value("COMPLETE"));
        assertStock(roulement, 5, 2);
    }

    @Test
    void demande_quandStockInsuffisant_reserveLeDisponibleEtNoteLeManque() throws Exception {
        demander(UUID.randomUUID(), 1, 1, ligne(roulement, 7))
                .andExpect(jsonPath("$.complete").value(false))
                .andExpect(jsonPath("$.lignes[0].quantiteReservee").value(5))
                .andExpect(jsonPath("$.lignes[0].quantiteManquante").value(2))
                .andExpect(jsonPath("$.lignes[0].statut").value("PARTIELLE"));
        assertStock(roulement, 5, 5);
        mvc.perform(get("/api/pieces/{id}", roulement.getId()).with(role("MAGASINIER")))
                .andExpect(jsonPath("$.quantiteDisponible").value(0))
                .andExpect(jsonPath("$.quantiteManquante").value(2));
    }

    @Test
    void demande_renvoyeeAvecLeMemeIdentifiant_neReservePasDeuxFois() throws Exception {
        UUID demande = UUID.randomUUID();
        demander(demande, 1, 1, ligne(roulement, 2));
        demander(demande, 1, 1, ligne(roulement, 2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lignes[0].quantiteReservee").value(2));
        assertStock(roulement, 5, 2);
    }

    @Test
    void demande_dUnePieceInconnue_neReserveRien() throws Exception {
        erreur(demanderBrut("""
                {"demandeId": "%s", "otId": 1, "priorite": 1,
                 "lignes": [%s, {"pieceId": 999999, "quantite": 1}]}
                """.formatted(UUID.randomUUID(), ligne(roulement, 2))), 404, "PIECE_INTROUVABLE");
        assertStock(roulement, 5, 0);
    }

    @Test
    void demande_quandChampsInvalides_renvoie400() throws Exception {
        erreur(demanderBrut("{\"lignes\": []}"), 400, "VALIDATION_ECHOUEE")
                .andExpect(jsonPath("$.details.demandeId").exists())
                .andExpect(jsonPath("$.details.lignes").exists());
        erreur(demander(UUID.randomUUID(), 1, 4, ligne(roulement, 0)), 400, "VALIDATION_ECHOUEE");
    }

    @Test
    void liste_estTrieeParPrioritePuisAnciennete() throws Exception {
        reserver(joint, 1, 3, 1, HIER);
        reserver(joint, 2, 1, 1, HIER.plusSeconds(60));
        reserver(joint, 3, 1, 1, HIER);
        mvc.perform(get("/api/reservations").with(role("TECHNICIEN")).param("pieceId", joint.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].otId", contains(3, 2, 1)))
                .andExpect(jsonPath("$.content[0].pieceReference").value("JOINT-40"));
    }

    @Test
    void liste_aPreparer_exclutCeQuiEstDejaSorti() throws Exception {
        Reservation sortie = reserver(joint, 1, 1, 2, HIER);
        Reservation aSortir = reserver(joint, 2, 1, 2, HIER);
        sortir("MAGASINIER", sortie, 2, null).andExpect(jsonPath("$.statut").value("SORTIE"));
        mvc.perform(get("/api/reservations").with(role("MAGASINIER")).param("aPreparer", "true"))
                .andExpect(jsonPath("$.content[*].id", contains(aSortir.getId().intValue())));
    }

    @ParameterizedTest
    @ValueSource(strings = {"MAGASINIER", "ADMIN"})
    void sortie_diminueLeStockEtEnregistreLeMouvement(String role) throws Exception {
        Reservation reservation = reserver(roulement, 7, 1, 3, HIER);
        sortir(role, reservation, 2, null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.quantiteSortie").value(2))
                .andExpect(jsonPath("$.statut").value("COMPLETE"));
        assertStock(roulement, 3, 1);
        Mouvement mouvement = mouvements.findAll().getLast();
        assertThat(mouvement.getType()).isEqualTo(TypeMouvement.SORTIE_OT);
        assertThat(mouvement.getVariation()).isEqualTo(-2);
        assertThat(mouvement.getOtId()).isEqualTo(7);
        assertThat(mouvement.getUtilisateurId()).isEqualTo(Jetons.UTILISATEUR);
    }

    @Test
    void sortie_auDelaDuReserve_exigeUnMotifEtLeDisponible() throws Exception {
        Reservation reservation = reserver(roulement, 1, 1, 2, HIER);
        reserver(roulement, 2, 1, 2, HIER);
        erreur(sortir("MAGASINIER", reservation, 3, " "), 400, "MOTIF_OBLIGATOIRE");
        // Une seule pièce est disponible : les 2 de l'autre OT ne sont jamais prises
        erreur(sortir("MAGASINIER", reservation, 4, "Pièce cassée au montage"), 409, "STOCK_INSUFFISANT");
        sortir("MAGASINIER", reservation, 3, "Pièce cassée au montage")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.quantiteSortie").value(3))
                .andExpect(jsonPath("$.quantiteReservee").value(2));
        assertStock(roulement, 2, 2);
    }

    @Test
    void transfert_versUnOtPlusPrioritaire_deplaceLaQuantite() throws Exception {
        Reservation source = reserver(roulement, 1, 3, 5, HIER);
        Reservation cible = reserver(roulement, 2, 1, 2, HIER);
        transferer("MAGASINIER", source, cible, 2)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source.statut").value("PARTIELLE"))
                .andExpect(jsonPath("$.source.quantiteReservee").value(3))
                .andExpect(jsonPath("$.cible.statut").value("COMPLETE"));
        assertStock(roulement, 5, 5);
    }

    @ParameterizedTest
    @CsvSource({"1, 1, TRANSFERT_NON_PRIORITAIRE", "3, 3, QUANTITE_TRANSFERT_INVALIDE"})
    void transfert_nonPrioritaireOuTropGrand_estRefuse(int prioriteSource, int quantite, String code)
            throws Exception {
        Reservation source = reserver(roulement, 1, prioriteSource, 5, HIER);
        Reservation cible = reserver(roulement, 2, 1, 2, HIER);
        erreur(transferer("MAGASINIER", source, cible, quantite), 409, code);
    }

    @Test
    void transfert_entrePiecesDifferentesOuReservationSortie_estRefuse() throws Exception {
        Reservation source = reserver(roulement, 1, 3, 5, HIER);
        erreur(transferer("MAGASINIER", source, reserver(joint, 2, 1, 1, HIER), 1), 409, "PIECES_DIFFERENTES");
        sortir("MAGASINIER", source, 5, null);
        erreur(transferer("MAGASINIER", source, reserver(roulement, 3, 1, 1, HIER), 1), 409,
                "RESERVATION_NON_ACTIVE");
    }

    @ParameterizedTest
    @ValueSource(strings = {"TECHNICIEN", "RESP_MAINTENANCE", "SERVICE"})
    void sortieEtTransfert_parUnAutreRole_renvoient403(String role) throws Exception {
        Reservation reservation = reserver(roulement, 1, 1, 2, HIER);
        erreur(sortir(role, reservation, 1, null), 403, "ACCES_REFUSE");
        erreur(transferer(role, reservation, reservation, 1), 403, "ACCES_REFUSE");
    }

    @Test
    void reservationInconnue_renvoie404() throws Exception {
        erreur(mvc.perform(post("/api/reservations/999999/sorties").with(role("MAGASINIER"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"quantite\": 1}")), 404, "RESERVATION_INTROUVABLE");
    }

    /** 5 comptés à 2 : les OT de priorité 3 perdent d'abord leur réservation, puis le plus récent. */
    @Test
    void correctionSousLeReserve_reduitLesOtLesMoinsPrioritaires() throws Exception {
        Reservation urgente = reserver(roulement, 1, 1, 1, HIER);
        Reservation ancienne = reserver(roulement, 2, 3, 2, HIER);
        Reservation recente = reserver(roulement, 3, 3, 2, HIER.plusSeconds(60));
        mvc.perform(post("/api/mouvements").with(role("MAGASINIER")).contentType(MediaType.APPLICATION_JSON).content("""
                        {"type": "CORRECTION_INVENTAIRE", "pieceId": %d, "quantitePhysiqueComptee": 2,
                         "motif": "Inventaire"}""".formatted(roulement.getId())))
                .andExpect(status().isCreated());
        assertThat(urgente.getStatut()).isEqualTo(StatutReservation.COMPLETE);
        assertThat(ancienne.getQuantiteReservee()).isEqualTo(1);
        assertThat(recente.getQuantiteReservee()).isZero();
        assertStock(roulement, 2, 2);
    }

    private Piece piece(String reference, int quantite) {
        Piece piece = new Piece(reference, "Pièce de test", "pièce", BigDecimal.TEN, 1L, 5, 0, 10, "A-1");
        piece.getStock().appliquer(quantite);
        return pieces.save(piece);
    }

    private Reservation reserver(Piece piece, long otId, int priorite, int quantite, Instant date) {
        return reservations.saveAndFlush(
                new Reservation(piece, otId, UUID.randomUUID(), priorite, quantite, date));
    }

    private static void assertStock(Piece piece, int physique, int reservee) {
        assertThat(piece.getStock().getQuantitePhysique()).isEqualTo(physique);
        assertThat(piece.getStock().getQuantiteReservee()).isEqualTo(reservee);
    }

    private static String ligne(Piece piece, int quantite) {
        return "{\"pieceId\": %d, \"quantite\": %d}".formatted(piece.getId(), quantite);
    }

    private ResultActions demander(UUID demande, long otId, int priorite, String... lignes) throws Exception {
        return demanderBrut("{\"demandeId\": \"%s\", \"otId\": %d, \"priorite\": %d, \"lignes\": [%s]}"
                .formatted(demande, otId, priorite, String.join(",", lignes)));
    }

    private ResultActions demanderBrut(String corps) throws Exception {
        return mvc.perform(post("/internal/reservations").with(role("SERVICE"))
                .contentType(MediaType.APPLICATION_JSON).content(corps));
    }

    private ResultActions sortir(String role, Reservation reservation, int quantite, String motif) throws Exception {
        String champMotif = motif == null ? "null" : "\"" + motif + "\"";
        return mvc.perform(post("/api/reservations/{id}/sorties", reservation.getId()).with(role(role))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"quantite\": %d, \"motif\": %s}".formatted(quantite, champMotif)));
    }

    private ResultActions transferer(String role, Reservation source, Reservation cible, int quantite)
            throws Exception {
        return mvc.perform(post("/api/reservations/{id}/transfert", source.getId()).with(role(role))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"reservationCibleId\": %d, \"quantite\": %d}".formatted(cible.getId(), quantite)));
    }

    private static ResultActions erreur(ResultActions reponse, int statut, String code) throws Exception {
        return reponse.andExpect(status().is(statut)).andExpect(jsonPath("$.code").value(code));
    }
}
