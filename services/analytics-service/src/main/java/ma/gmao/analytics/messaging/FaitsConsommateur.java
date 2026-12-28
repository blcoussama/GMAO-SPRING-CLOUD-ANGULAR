package ma.gmao.analytics.messaging;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import ma.gmao.analytics.service.EnregistrementService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** Événements des autres services, transformés en faits pour les indicateurs. */
@Component
public class FaitsConsommateur {

    private final TraitementUnique traitement;
    private final EnregistrementService faits;

    public FaitsConsommateur(TraitementUnique traitement, EnregistrementService faits) {
        this.traitement = traitement;
        this.faits = faits;
    }

    public record OtCree(Long otId, String type, Long equipementId, Boolean avecArret, Instant dateDeclaration,
                         Instant dateCreation, List<String> technicienIds) {
    }

    record OtStatut(Long otId, String nouveauStatut, Instant dateChangement) {
    }

    record OtAffectation(Long otId, List<String> technicienIds) {
    }

    record Ot(Long otId) {
    }

    record Demande(String cause, List<Ligne> lignes) {
    }

    record Ligne(Long pieceId, int quantiteManquante) {
    }

    public record Mouvement(Long pieceId, String typeMouvement, int quantite, int quantitePhysiqueApres,
                            BigDecimal prixUnitaire, Instant date) {
    }

    record Achat(Long pieceId, Integer quantite, Integer quantiteRecue) {
    }

    @KafkaListener(topics = "ot-events")
    public void recevoirOt(String message) {
        traitement.traiter(message, evenement -> {
            switch (evenement.type()) {
                case "OtCree" -> faits.creerOt(traitement.lire(evenement.payload(), OtCree.class));
                case "OtStatutModifie" -> {
                    OtStatut statut = traitement.lire(evenement.payload(), OtStatut.class);
                    faits.changerStatut(statut.otId(), statut.nouveauStatut(), statut.dateChangement());
                }
                case "OtAffectationModifiee" -> {
                    OtAffectation affectation = traitement.lire(evenement.payload(), OtAffectation.class);
                    faits.affecter(affectation.otId(), affectation.technicienIds());
                }
                case "OtAnnule" -> faits.annuler(traitement.lire(evenement.payload(), Ot.class).otId());
                default -> {
                    // Clôture et priorité ne changent pas le temps d'arrêt
                }
            }
        });
    }

    /** Une demande de pièces compte une fois par pièce ; les changements qui suivent ne comptent pas. */
    @KafkaListener(topics = "reservation-events")
    public void recevoirReservation(String message) {
        traitement.traiter(message, evenement -> {
            if (!"ReservationPartielle".equals(evenement.type()) && !"ReservationComplete".equals(evenement.type())) {
                return;
            }
            Demande demande = traitement.lire(evenement.payload(), Demande.class);
            if ("DEMANDE".equals(demande.cause())) {
                demande.lignes().forEach(ligne -> faits.ajouterDemande(ligne.pieceId(),
                        ligne.quantiteManquante() > 0, evenement.occurredAt()));
            }
        });
    }

    @KafkaListener(topics = "stock-mouvements")
    public void recevoirMouvement(String message) {
        traitement.traiter(message, evenement ->
                faits.ajouterMouvement(traitement.lire(evenement.payload(), Mouvement.class)));
    }

    @KafkaListener(topics = {"reappro-alertes", "achat-events"})
    public void recevoirAchat(String message) {
        traitement.traiter(message, evenement -> {
            Achat achat = traitement.lire(evenement.payload(), Achat.class);
            switch (evenement.type()) {
                case "AlerteReappro" -> faits.ajouterAlerte(achat.pieceId(), evenement.occurredAt());
                case "CommandeEnvoyee" ->
                        faits.ajouterCommande(achat.pieceId(), achat.quantite(), evenement.occurredAt());
                case "ReceptionEnregistree" ->
                        faits.ajouterReception(achat.pieceId(), achat.quantiteRecue(), evenement.occurredAt());
                default -> {
                    // Les demandes d'achat ne sont pas encore des achats
                }
            }
        });
    }
}
