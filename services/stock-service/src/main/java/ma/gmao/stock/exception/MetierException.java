package ma.gmao.stock.exception;

import java.util.Map;

import org.springframework.http.HttpStatus;

/** Demande refusée par une règle de gestion : statut HTTP, code du contrat d'API et message en français. */
public class MetierException extends RuntimeException {

    private final HttpStatus statut;
    private final String code;
    private final transient Map<String, Object> details;

    private MetierException(HttpStatus statut, String code, String message, Map<String, Object> details) {
        super(message);
        this.statut = statut;
        this.code = code;
        this.details = details;
    }

    private MetierException(HttpStatus statut, String code, String message) {
        this(statut, code, message, Map.of());
    }

    /** Champ refusé par un contrôle qui dépend d'un autre champ ou du stock : même réponse qu'avec @Valid. */
    public static MetierException champInvalide(String champ, String message) {
        return new MetierException(HttpStatus.BAD_REQUEST, "VALIDATION_ECHOUEE",
                "Certains champs sont manquants ou invalides.", Map.of(champ, message));
    }

    public static MetierException typeMouvementInterdit() {
        return new MetierException(HttpStatus.BAD_REQUEST, "TYPE_MOUVEMENT_INTERDIT",
                "Une entrée vient d'une réception de commande et une sortie d'une réservation : "
                        + "elles ne se saisissent pas ici.");
    }

    public static MetierException quantiteObligatoire() {
        return new MetierException(HttpStatus.BAD_REQUEST, "QUANTITE_OBLIGATOIRE",
                "La quantité est obligatoire pour un retour fournisseur ou une mise au rebut.");
    }

    public static MetierException pieceIntrouvable(Long id) {
        return new MetierException(HttpStatus.NOT_FOUND, "PIECE_INTROUVABLE",
                "Aucune pièce ne porte l'identifiant " + id + ".");
    }

    public static MetierException referenceDejaUtilisee(String reference) {
        return new MetierException(HttpStatus.CONFLICT, "REFERENCE_DEJA_UTILISEE",
                "Une autre pièce porte déjà la référence « " + reference + " ».");
    }

    public static MetierException stockInsuffisant(int disponible, int demande) {
        return new MetierException(HttpStatus.CONFLICT, "STOCK_INSUFFISANT",
                "Stock disponible insuffisant : quantité disponible " + disponible + ", demandée " + demande + ".");
    }

    public static MetierException retourSuperieurAuxSorties(long aRendre, int demande) {
        return new MetierException(HttpStatus.CONFLICT, "RETOUR_SUPERIEUR_AUX_SORTIES",
                "Retour supérieur aux sorties de cette pièce pour cet OT : quantité à rendre " + aRendre
                        + ", demandée " + demande + ".");
    }

    public static MetierException pieceNonDormante() {
        return new MetierException(HttpStatus.CONFLICT, "PIECE_NON_DORMANTE",
                "La pièce n'est pas dormante : aucune décision n'est à prendre.");
    }

    public static MetierException reservationIntrouvable(Long id) {
        return new MetierException(HttpStatus.NOT_FOUND, "RESERVATION_INTROUVABLE",
                "Aucune réservation ne porte l'identifiant " + id + ".");
    }

    public static MetierException reservationNonActive() {
        return new MetierException(HttpStatus.CONFLICT, "RESERVATION_NON_ACTIVE",
                "La réservation est déjà sortie ou libérée.");
    }

    public static MetierException piecesDifferentes() {
        return new MetierException(HttpStatus.CONFLICT, "PIECES_DIFFERENTES",
                "Les deux réservations ne portent pas sur la même pièce.");
    }

    public static MetierException transfertNonPrioritaire() {
        return new MetierException(HttpStatus.CONFLICT, "TRANSFERT_NON_PRIORITAIRE",
                "Le transfert n'est possible que vers un OT plus prioritaire.");
    }

    public static MetierException quantiteTransfertInvalide(int maximum, int demande) {
        return new MetierException(HttpStatus.CONFLICT, "QUANTITE_TRANSFERT_INVALIDE",
                "Quantité transférable : " + maximum + ", demandée : " + demande + ".");
    }

    public static MetierException seuilsIncoherents() {
        return new MetierException(HttpStatus.BAD_REQUEST, "SEUILS_INCOHERENTS",
                "Le seuil max doit être supérieur ou égal au seuil min.");
    }

    public static MetierException motifObligatoire() {
        return new MetierException(HttpStatus.BAD_REQUEST, "MOTIF_OBLIGATOIRE",
                "Un motif est obligatoire pour sortir plus que la quantité réservée.");
    }

    public HttpStatus getStatut() {
        return statut;
    }

    public String getCode() {
        return code;
    }

    public Map<String, Object> getDetails() {
        return details;
    }
}
