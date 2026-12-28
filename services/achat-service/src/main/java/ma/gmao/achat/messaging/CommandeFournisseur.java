package ma.gmao.achat.messaging;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Messages échangés avec le fournisseur par RabbitMQ. */
public final class CommandeFournisseur {

    private CommandeFournisseur() {
    }

    /** Commande envoyée (exchange commandes-fournisseurs). */
    public record Envoi(UUID messageId, Instant occurredAt, Long commandeId, String numero, Long fournisseurId,
                        Instant dateCommande, List<Ligne> lignes) {
    }

    public record Ligne(Long pieceId, int quantite, BigDecimal prixUnitaire, int delaiApproJours) {
    }

    /** Réponse du fournisseur (exchange commandes-confirmations). */
    public record Confirmation(UUID messageId, Instant occurredAt, Long commandeId, String numero,
                               LocalDate dateLivraisonPrevue) {
    }
}
