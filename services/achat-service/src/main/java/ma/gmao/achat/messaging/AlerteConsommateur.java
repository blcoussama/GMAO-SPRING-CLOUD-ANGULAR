package ma.gmao.achat.messaging;

import java.math.BigDecimal;

import ma.gmao.achat.service.DemandeAchatService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** Alertes du Stock Service : chacune crée ou complète la demande d'achat de la pièce. */
@Component
public class AlerteConsommateur {

    private final TraitementUnique traitement;
    private final DemandeAchatService demandes;

    public AlerteConsommateur(TraitementUnique traitement, DemandeAchatService demandes) {
        this.traitement = traitement;
        this.demandes = demandes;
    }

    /** otId : OT bloqué, null pour une alerte ordinaire. */
    public record Alerte(Long pieceId, Long fournisseurId, BigDecimal prixUnitaire, int delaiApproJours,
                         int quantiteProposee, Long otId, int quantiteEnCommande) {
    }

    @KafkaListener(topics = "reappro-alertes")
    public void recevoir(String message) {
        traitement.traiter(message, evenement -> {
            if ("AlerteReappro".equals(evenement.type())) {
                demandes.traiterAlerte(traitement.lire(evenement.payload(), Alerte.class));
            }
        });
    }
}
