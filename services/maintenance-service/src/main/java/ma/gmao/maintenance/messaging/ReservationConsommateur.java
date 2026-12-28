package ma.gmao.maintenance.messaging;

import ma.gmao.maintenance.service.DemandePiecesService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** Pièces d'un OT devenues manquantes ou toutes réservées dans le Stock Service. */
@Component
public class ReservationConsommateur {

    private final TraitementUnique traitement;
    private final DemandePiecesService demandes;

    public ReservationConsommateur(TraitementUnique traitement, DemandePiecesService demandes) {
        this.traitement = traitement;
        this.demandes = demandes;
    }

    record Reservation(Long otId) {
    }

    @KafkaListener(topics = "reservation-events")
    public void recevoir(String message) {
        traitement.traiter(message, evenement -> {
            switch (evenement.type()) {
                case "ReservationPartielle" -> demandes.actualiserReservations(
                        traitement.lire(evenement.payload(), Reservation.class).otId(), false);
                case "ReservationComplete" -> demandes.actualiserReservations(
                        traitement.lire(evenement.payload(), Reservation.class).otId(), true);
                default -> {
                    // ReservationTransferee : l'état des deux OT est publié à part
                }
            }
        });
    }
}
