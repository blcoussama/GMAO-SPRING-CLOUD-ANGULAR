package ma.gmao.maintenance.messaging;

import ma.gmao.maintenance.service.DemandePiecesService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** Pièces d'un OT devenues manquantes ou toutes réservées dans le Stock Service ; les techniciens sont prévenus. */
@Component
public class ReservationConsommateur {

    private final TraitementUnique traitement;
    private final DemandePiecesService demandes;

    public ReservationConsommateur(TraitementUnique traitement, DemandePiecesService demandes) {
        this.traitement = traitement;
        this.demandes = demandes;
    }

    /** cause : ce qui a changé les réservations (DEMANDE, RECEPTION, TRANSFERT ou CORRECTION_INVENTAIRE). */
    record Reservation(Long otId, String cause) {
    }

    record Transfert(Long otSourceId) {
    }

    @KafkaListener(topics = "reservation-events")
    public void recevoir(String message) {
        traitement.traiter(message, evenement -> {
            switch (evenement.type()) {
                case "ReservationPartielle" -> {
                    Reservation reservation = traitement.lire(evenement.payload(), Reservation.class);
                    demandes.actualiserReservations(reservation.otId(), false);
                    if ("CORRECTION_INVENTAIRE".equals(reservation.cause())) {
                        demandes.prevenirTechniciens(reservation.otId(), "RESERVATION_REDUITE",
                                "des pièces réservées manquent après un inventaire.");
                    }
                }
                case "ReservationComplete" -> {
                    Long otId = traitement.lire(evenement.payload(), Reservation.class).otId();
                    demandes.actualiserReservations(otId, true);
                    demandes.prevenirTechniciens(otId, "PIECES_PRETES",
                            "toutes vos pièces sont prêtes au magasin.");
                }
                // L'état des deux OT est publié à part
                case "ReservationTransferee" -> demandes.prevenirTechniciens(
                        traitement.lire(evenement.payload(), Transfert.class).otSourceId(), "RESERVATION_TRANSFEREE",
                        "une pièce réservée a été transférée vers un ordre de travail plus prioritaire.");
                default -> {
                    // Type ajouté plus tard au contrat : sans effet sur l'OT
                }
            }
        });
    }
}
