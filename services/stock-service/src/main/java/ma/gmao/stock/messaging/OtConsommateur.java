package ma.gmao.stock.messaging;

import ma.gmao.stock.service.ReservationService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** OT clôturé ou annulé : ses réservations sont libérées. Priorité modifiée : l'ordre de service suit. */
@Component
public class OtConsommateur {

    private final TraitementUnique traitement;
    private final ReservationService reservations;

    public OtConsommateur(TraitementUnique traitement, ReservationService reservations) {
        this.traitement = traitement;
        this.reservations = reservations;
    }

    record Ot(Long otId, Integer nouvellePriorite) {
    }

    @KafkaListener(topics = "ot-events")
    public void recevoir(String message) {
        traitement.traiter(message, evenement -> {
            switch (evenement.type()) {
                case "OtCloture", "OtAnnule" ->
                        reservations.liberer(traitement.lire(evenement.payload(), Ot.class).otId());
                case "OtPrioriteModifiee" -> {
                    Ot ot = traitement.lire(evenement.payload(), Ot.class);
                    reservations.changerPriorite(ot.otId(), ot.nouvellePriorite());
                }
                default -> {
                    // Les autres événements d'un OT ne changent pas ses réservations
                }
            }
        });
    }
}
