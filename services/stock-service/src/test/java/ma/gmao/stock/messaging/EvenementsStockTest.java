package ma.gmao.stock.messaging;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import ma.gmao.stock.dto.MouvementRequete;
import ma.gmao.stock.dto.ParametresCalculRequete;
import ma.gmao.stock.dto.ParametresCalculResultatDto;
import ma.gmao.stock.dto.ReservationDemandeRequete;
import ma.gmao.stock.dto.TransfertRequete;
import ma.gmao.stock.entity.ClasseAbc;
import ma.gmao.stock.entity.EtatDormance;
import ma.gmao.stock.entity.Piece;
import ma.gmao.stock.entity.Reservation;
import ma.gmao.stock.entity.StatutReservation;
import ma.gmao.stock.entity.TypeMouvement;
import ma.gmao.stock.messaging.EvenementsStock.AlerteReappro;
import ma.gmao.stock.messaging.EvenementsStock.Cause;
import ma.gmao.stock.messaging.EvenementsStock.MouvementEnregistre;
import ma.gmao.stock.messaging.EvenementsStock.ReservationComplete;
import ma.gmao.stock.messaging.EvenementsStock.ReservationPartielle;
import ma.gmao.stock.messaging.EvenementsStock.ReservationTransferee;
import ma.gmao.stock.messaging.PublicationEvenements.Fait;
import ma.gmao.stock.repository.PieceRepository;
import ma.gmao.stock.repository.ReservationRepository;
import ma.gmao.stock.service.MouvementService;
import ma.gmao.stock.service.ReservationService;
import ma.gmao.stock.service.SeuilService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.transaction.annotation.Transactional;

/** Effets des événements reçus, et événements publiés ; chaque test est annulé à la fin. */
@SpringBootTest
@Transactional
@RecordApplicationEvents
class EvenementsStockTest {

    private static final String AUTEUR = "magasinier-1";
    private static final Instant HIER = Instant.parse("2026-01-10T08:00:00Z");

    @Autowired
    private OtConsommateur ots;
    @Autowired
    private AchatConsommateur achats;
    @Autowired
    private ReservationService service;
    @Autowired
    private MouvementService mouvements;
    @Autowired
    private SeuilService seuils;
    @Autowired
    private PieceRepository pieces;
    @Autowired
    private ReservationRepository reservations;
    @Autowired
    private ApplicationEvents evenements;

    /** Exemple du roulement : 1 en stock pour 2 demandés, seuils 0 et 4. */
    @Test
    void demandePartielle_publieLeManqueEtUneAlerteUrgente() {
        Piece roulement = piece(1, 0, 4);

        demander(roulement, 153, 1, 2);

        ReservationPartielle partielle = seul(ReservationPartielle.class);
        assertThat(partielle.cause()).isEqualTo(Cause.DEMANDE);
        assertThat(partielle.demandeId()).isNotNull();
        assertThat(partielle.lignes().getFirst().quantiteManquante()).isEqualTo(1);
        AlerteReappro alerte = seul(AlerteReappro.class);
        assertThat(alerte.urgente()).isTrue();
        assertThat(alerte.otId()).isEqualTo(153);
        assertThat(alerte.quantiteProposee()).isEqualTo(4);
    }

    @Test
    void demandeComplete_audessusDuSeuil_nePublieAucuneAlerte() {
        demander(piece(10, 2, 12), 153, 1, 2);
        assertThat(seul(ReservationComplete.class).otId()).isEqualTo(153);
        assertThat(publies(AlerteReappro.class)).isEmpty();
    }

    @Test
    void demandeRenvoyee_nePublieRienDePlus() {
        Piece roulement = piece(1, 0, 4);
        ReservationDemandeRequete demande = demande(roulement, 153, 1, 2);
        service.reserver(demande);
        service.reserver(demande);
        assertThat(publies(ReservationPartielle.class)).hasSize(1);
        assertThat(publies(AlerteReappro.class)).hasSize(1);
    }

    @Test
    void alerte_quandLaQuantiteProposeeEstNulle_nEstPasEmise() {
        // Seuils à 0 et rien en stock : la condition est remplie, mais il n'y a rien à acheter
        Piece jamaisRachetee = piece(1, 0, 0);
        mouvements.enregistrer(new MouvementRequete(TypeMouvement.MISE_AU_REBUT, jamaisRachetee.getId(), 1, null,
                null, "Abîmée"), AUTEUR);
        assertThat(seul(MouvementEnregistre.class).variation()).isEqualTo(-1);
        assertThat(publies(AlerteReappro.class)).isEmpty();
    }

    @Test
    void enCommande_suitLesDemandesEtLesCommandes_etEviteUneDeuxiemeAlerte() {
        Piece roulement = piece(3, 2, 10);
        achat("DemandeAchatOuverte", roulement, "\"quantite\": 7");
        assertEnCommande(roulement, 7);
        achat("DemandeAchatModifiee", roulement, "\"ancienneQuantite\": 7, \"nouvelleQuantite\": 8");
        assertEnCommande(roulement, 8);
        achat("CommandeEnvoyee", roulement, "\"quantite\": 10, \"quantiteDemandeAchat\": 8");
        assertEnCommande(roulement, 10);
        rebut(roulement, 2);
        assertThat(publies(AlerteReappro.class)).isEmpty();

        achat("CommandeAnnulee", roulement, "\"quantiteNonRecue\": 10");
        assertEnCommande(roulement, 0);
        assertThat(seul(AlerteReappro.class).quantiteProposee()).isEqualTo(9);
    }

    @Test
    void demandeRejetee_suspendLesAlertesJusquAuProchainMouvement() {
        Piece roulement = piece(3, 5, 10);
        achat("DemandeAchatOuverte", roulement, "\"quantite\": 7");
        achat("DemandeAchatRejetee", roulement, "\"quantite\": 7, \"motifRejet\": \"Trop cher\"");
        demander(roulement, 1, 3, 1);
        assertThat(publies(AlerteReappro.class)).isEmpty();
        rebut(roulement, 1);
        assertThat(publies(AlerteReappro.class)).hasSize(1);
    }

    @Test
    void reception_sertDAbordLOtLePlusPrioritairePuisLePlusAncien() {
        Piece roulement = piece(0, 0, 10);
        Reservation basse = attente(roulement, 1, 3, 2, HIER);
        Reservation recente = attente(roulement, 2, 1, 2, HIER.plusSeconds(60));
        Reservation ancienne = attente(roulement, 3, 1, 2, HIER);
        achat("DemandeAchatOuverte", roulement, "\"quantite\": 5");

        achat("ReceptionEnregistree", roulement, "\"commandeId\": 42, \"quantiteRecue\": 3, \"auteurId\": \"m\"");

        assertThat(ancienne.getStatut()).isEqualTo(StatutReservation.COMPLETE);
        assertThat(recente.getQuantiteReservee()).isEqualTo(1);
        assertThat(basse.getQuantiteReservee()).isZero();
        assertEnCommande(roulement, 2);
        MouvementEnregistre entree = seul(MouvementEnregistre.class);
        assertThat(entree.typeMouvement()).isEqualTo(TypeMouvement.ENTREE);
        assertThat(entree.commandeId()).isEqualTo(42);
        assertThat(seul(ReservationComplete.class).otId()).isEqualTo(3);
        assertThat(seul(ReservationComplete.class).cause()).isEqualTo(Cause.RECEPTION);
        assertThat(seul(ReservationPartielle.class).otId()).isEqualTo(2);
    }

    @Test
    void otClotureOuAnnule_libereCeQuiNEstPasSorti_etSertLesOtEnAttente() {
        Piece roulement = piece(5, 0, 10);
        Reservation source = attente(roulement, 1, 1, 5, HIER);
        Reservation suivante = attente(roulement, 2, 2, 3, HIER);

        ots.recevoir(message("OtAnnule", "{\"otId\": 1, \"equipementId\": 9, \"motif\": \"Doublon\"}"));

        assertThat(source.getStatut()).isEqualTo(StatutReservation.LIBEREE);
        assertThat(suivante.getStatut()).isEqualTo(StatutReservation.COMPLETE);
        assertThat(roulement.getStock().getQuantiteReservee()).isEqualTo(3);
        assertThat(seul(ReservationComplete.class).otId()).isEqualTo(2);
    }

    @Test
    void prioriteModifiee_changeLOrdreDeService() {
        Piece roulement = piece(0, 0, 10);
        Reservation reservation = attente(roulement, 1, 3, 2, HIER);
        ots.recevoir(message("OtPrioriteModifiee", "{\"otId\": 1, \"anciennePriorite\": 3, \"nouvellePriorite\": 1}"));
        assertThat(reservation.getPriorite()).isEqualTo(1);
    }

    @Test
    void memeEvenementRecuDeuxFois_nAQuUnEffet() {
        Piece roulement = piece(0, 0, 10);
        String message = message("DemandeAchatOuverte",
                "{\"pieceId\": %d, \"quantite\": 4}".formatted(roulement.getId()));
        achats.recevoir(message);
        achats.recevoir(message);
        assertEnCommande(roulement, 4);
    }

    @Test
    void transfert_publieLesDeuxOt() {
        Piece roulement = piece(2, 0, 10);
        Reservation source = attente(roulement, 1, 3, 2, HIER);
        Reservation cible = attente(roulement, 2, 1, 1, HIER);
        service.transferer(source.getId(), new TransfertRequete(cible.getId(), 1), AUTEUR);
        assertThat(seul(ReservationTransferee.class).otSourceId()).isEqualTo(1);
        assertThat(seul(ReservationPartielle.class).otId()).isEqualTo(1);
        assertThat(seul(ReservationComplete.class).otId()).isEqualTo(2);
    }

    @Test
    void calculMensuel_respecteLesVerrousEtVerifieLesAlertes() {
        Piece libre = piece(3, 0, 10);
        Piece verrouillee = piece(3, 1, 5);
        verrouillee.fixerSeuils(1, 5, true);
        Piece recente = piece(30, 2, 5);

        ParametresCalculResultatDto resultat = seuils.enregistrerCalcul(new ParametresCalculRequete("2027-01",
                List.of(ligne(libre, 7, 17), ligne(verrouillee, 7, 17), ligne(recente, null, null))));

        assertThat(resultat).isEqualTo(new ParametresCalculResultatDto(3, 1, 1));
        assertThat(libre.getStockMin()).isEqualTo(7);
        assertThat(verrouillee.getStockMin()).isEqualTo(1);
        assertThat(verrouillee.getClasseAbc()).isEqualTo(ClasseAbc.A);
        assertThat(recente.getStockMin()).isEqualTo(2);
        assertThat(seul(AlerteReappro.class).pieceId()).isEqualTo(libre.getId());
        assertThat(seul(AlerteReappro.class).urgente()).isFalse();
    }

    private Piece piece(int quantite, int min, int max) {
        Piece piece = new Piece("TEST-" + UUID.randomUUID(), "Pièce de test", "pièce", BigDecimal.TEN, 1L, 5, min, max,
                "A-1");
        piece.getStock().appliquer(quantite);
        return pieces.saveAndFlush(piece);
    }

    private Reservation attente(Piece piece, long otId, int priorite, int quantite, Instant date) {
        return reservations.saveAndFlush(
                new Reservation(piece, otId, UUID.randomUUID(), priorite, quantite, date));
    }

    private void demander(Piece piece, long otId, int priorite, int quantite) {
        service.reserver(demande(piece, otId, priorite, quantite));
    }

    private static ReservationDemandeRequete demande(Piece piece, long otId, int priorite, int quantite) {
        return new ReservationDemandeRequete(UUID.randomUUID(), otId, priorite,
                List.of(new ReservationDemandeRequete.Ligne(piece.getId(), quantite)));
    }

    private void rebut(Piece piece, int quantite) {
        mouvements.enregistrer(new MouvementRequete(TypeMouvement.MISE_AU_REBUT, piece.getId(), quantite, null, null,
                "Abîmée"), AUTEUR);
    }

    private static ParametresCalculRequete.Ligne ligne(Piece piece, Integer min, Integer max) {
        return new ParametresCalculRequete.Ligne(piece.getId(), ClasseAbc.A, 1, EtatDormance.ACTIVE, min, max);
    }

    private void achat(String type, Piece piece, String champs) {
        achats.recevoir(message(type, "{\"pieceId\": %d, %s}".formatted(piece.getId(), champs)));
    }

    static String message(String type, String contenu) {
        return """
                {"eventId": "%s", "type": "%s", "occurredAt": "2026-12-16T10:00:00Z", "source": "test", "payload": %s}
                """.formatted(UUID.randomUUID(), type, contenu);
    }

    private static void assertEnCommande(Piece piece, int quantite) {
        assertThat(piece.getStock().getQuantiteEnCommande()).isEqualTo(quantite);
    }

    private <T> List<T> publies(Class<T> type) {
        return evenements.stream(Fait.class).map(Fait::contenu).filter(type::isInstance).map(type::cast).toList();
    }

    private <T> T seul(Class<T> type) {
        assertThat(publies(type)).hasSize(1);
        return publies(type).getFirst();
    }
}
