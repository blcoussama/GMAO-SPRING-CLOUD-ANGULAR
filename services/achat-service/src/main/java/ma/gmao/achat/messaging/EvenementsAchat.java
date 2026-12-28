package ma.gmao.achat.messaging;

import java.math.BigDecimal;
import java.time.Instant;

import ma.gmao.achat.entity.Commande;
import ma.gmao.achat.entity.DemandeAchat;
import ma.gmao.achat.entity.LigneCommande;
import ma.gmao.achat.entity.OrigineDA;
import ma.gmao.achat.entity.Reception;
import org.springframework.stereotype.Component;

/** Événements des achats, au format du contrat achat-events : un événement par pièce. */
@Component
public class EvenementsAchat {

    private static final String TOPIC = "achat-events";

    private final PublicationEvenements publication;

    public EvenementsAchat(PublicationEvenements publication) {
        this.publication = publication;
    }

    public record DemandeAchatOuverte(Long demandeAchatId, Long pieceId, int quantite, boolean urgente,
                                      OrigineDA origine, Long otId) {
    }

    public record DemandeAchatModifiee(Long demandeAchatId, Long pieceId, int ancienneQuantite,
                                       int nouvelleQuantite, boolean urgente, Long otId) {
    }

    public record DemandeAchatRejetee(Long demandeAchatId, Long pieceId, int quantite, String motifRejet,
                                      String auteurId) {
    }

    public record CommandeEnvoyee(Long commandeId, String numero, Long fournisseurId, Long pieceId, int quantite,
                                  Long demandeAchatId, int quantiteDemandeAchat) {
    }

    public record CommandeAnnulee(Long commandeId, Long pieceId, int quantiteNonRecue, String auteurId) {
    }

    public record ReceptionEnregistree(Long commandeId, Long receptionId, Long pieceId, int quantiteRecue,
                                       int quantiteRestante, BigDecimal prixUnitaire, String auteurId,
                                       Instant dateReception) {
    }

    public void ouverture(DemandeAchat demande) {
        publication.publier(TOPIC, demande.getPieceId(), new DemandeAchatOuverte(demande.getId(),
                demande.getPieceId(), demande.getQuantite(), demande.isUrgente(), demande.getOrigine(),
                demande.getOtId()));
    }

    public void modification(DemandeAchat demande, int ancienneQuantite) {
        publication.publier(TOPIC, demande.getPieceId(), new DemandeAchatModifiee(demande.getId(),
                demande.getPieceId(), ancienneQuantite, demande.getQuantite(), demande.isUrgente(),
                demande.getOtId()));
    }

    public void rejet(DemandeAchat demande) {
        publication.publier(TOPIC, demande.getPieceId(), new DemandeAchatRejetee(demande.getId(),
                demande.getPieceId(), demande.getQuantite(), demande.getMotifRejet(), demande.getDecideurId()));
    }

    public void envoi(Commande commande) {
        commande.getLignes().forEach(ligne -> publication.publier(TOPIC, ligne.getPieceId(),
                new CommandeEnvoyee(commande.getId(), commande.getNumero(), commande.getFournisseurId(),
                        ligne.getPieceId(), ligne.getQuantite(), ligne.getDemandeAchatId(), ligne.getQuantite())));
    }

    public void annulation(Commande commande, String auteurId) {
        commande.getLignes().forEach(ligne -> publication.publier(TOPIC, ligne.getPieceId(),
                new CommandeAnnulee(commande.getId(), ligne.getPieceId(), ligne.getQuantiteAttendue(), auteurId)));
    }

    public void reception(Commande commande, Reception reception) {
        reception.getQuantites().forEach((pieceId, quantite) -> {
            LigneCommande ligne = commande.ligne(pieceId);
            publication.publier(TOPIC, pieceId, new ReceptionEnregistree(commande.getId(), reception.getId(), pieceId,
                    quantite, ligne.getQuantiteAttendue(), ligne.getPrixUnitaire(), reception.getAuteurId(),
                    reception.getDateReception()));
        });
    }
}
