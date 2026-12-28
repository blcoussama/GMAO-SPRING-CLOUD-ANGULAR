package ma.gmao.stock.messaging;

import ma.gmao.stock.service.ApprovisionnementService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** Achats : quantité en commande tenue à jour, et entrée en stock à la réception. */
@Component
public class AchatConsommateur {

    private final TraitementUnique traitement;
    private final ApprovisionnementService approvisionnement;

    public AchatConsommateur(TraitementUnique traitement, ApprovisionnementService approvisionnement) {
        this.traitement = traitement;
        this.approvisionnement = approvisionnement;
    }

    record Demande(Long pieceId, int quantite) {
    }

    record DemandeModifiee(Long pieceId, int ancienneQuantite, int nouvelleQuantite) {
    }

    record Commande(Long pieceId, int quantite, int quantiteDemandeAchat) {
    }

    record Annulation(Long pieceId, int quantiteNonRecue) {
    }

    record Reception(Long pieceId, Long commandeId, int quantiteRecue, String auteurId) {
    }

    @KafkaListener(topics = "achat-events")
    public void recevoir(String message) {
        traitement.traiter(message, evenement -> {
            switch (evenement.type()) {
                case "DemandeAchatOuverte" -> {
                    Demande demande = traitement.lire(evenement.payload(), Demande.class);
                    approvisionnement.changerEnCommande(demande.pieceId(), demande.quantite());
                }
                case "DemandeAchatModifiee" -> {
                    DemandeModifiee demande = traitement.lire(evenement.payload(), DemandeModifiee.class);
                    approvisionnement.changerEnCommande(demande.pieceId(),
                            demande.nouvelleQuantite() - demande.ancienneQuantite());
                }
                case "DemandeAchatRejetee" -> {
                    Demande demande = traitement.lire(evenement.payload(), Demande.class);
                    approvisionnement.rejeterDemande(demande.pieceId(), demande.quantite());
                }
                case "CommandeEnvoyee" -> {
                    Commande commande = traitement.lire(evenement.payload(), Commande.class);
                    approvisionnement.changerEnCommande(commande.pieceId(),
                            commande.quantite() - commande.quantiteDemandeAchat());
                }
                case "CommandeAnnulee" -> {
                    Annulation annulation = traitement.lire(evenement.payload(), Annulation.class);
                    approvisionnement.annulerCommande(annulation.pieceId(), annulation.quantiteNonRecue());
                }
                case "ReceptionEnregistree" -> {
                    Reception reception = traitement.lire(evenement.payload(), Reception.class);
                    approvisionnement.recevoir(reception.pieceId(), reception.commandeId(),
                            reception.quantiteRecue(), reception.auteurId());
                }
                default -> {
                    // Type ajouté plus tard au contrat : sans effet sur le stock
                }
            }
        });
    }
}
