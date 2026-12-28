package ma.gmao.achat.exception;

import java.util.Map;

import ma.gmao.achat.entity.StatutCommande;
import ma.gmao.achat.entity.StatutDA;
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

    public static MetierException motifObligatoire() {
        return new MetierException(HttpStatus.BAD_REQUEST, "MOTIF_OBLIGATOIRE",
                "Un motif est obligatoire pour rejeter une demande d'achat.");
    }

    public static MetierException quantiteObligatoire() {
        return new MetierException(HttpStatus.BAD_REQUEST, "QUANTITE_OBLIGATOIRE",
                "La quantité est obligatoire pour modifier une demande d'achat.");
    }

    public static MetierException demandeIntrouvable(Long id) {
        return new MetierException(HttpStatus.NOT_FOUND, "DEMANDE_ACHAT_INTROUVABLE",
                "Aucune demande d'achat ne porte l'identifiant " + id + ".");
    }

    public static MetierException fournisseurIntrouvable(Long id) {
        return new MetierException(HttpStatus.NOT_FOUND, "FOURNISSEUR_INTROUVABLE",
                "Aucun fournisseur ne porte l'identifiant " + id + ".");
    }

    public static MetierException commandeIntrouvable(Long id) {
        return new MetierException(HttpStatus.NOT_FOUND, "COMMANDE_INTROUVABLE",
                "Aucune commande ne porte l'identifiant " + id + ".");
    }

    public static MetierException demandeDejaOuverte(Long demandeAchatId) {
        return new MetierException(HttpStatus.CONFLICT, "DEMANDE_ACHAT_DEJA_OUVERTE",
                "Une demande d'achat est déjà ouverte pour cette pièce.", Map.of("demandeAchatId", demandeAchatId));
    }

    public static MetierException statutDemandeIncompatible(StatutDA statut) {
        return new MetierException(HttpStatus.CONFLICT, "STATUT_DEMANDE_INCOMPATIBLE",
                "Action impossible : la demande d'achat est au statut " + statut + ".");
    }

    public static MetierException fournisseursDifferents() {
        return new MetierException(HttpStatus.CONFLICT, "FOURNISSEURS_DIFFERENTS",
                "Une commande ne regroupe que des demandes d'un même fournisseur.");
    }

    public static MetierException commandeNonAnnulable(StatutCommande statut) {
        return new MetierException(HttpStatus.CONFLICT, "COMMANDE_NON_ANNULABLE",
                "La commande ne peut plus être annulée : elle est au statut " + statut + ".");
    }

    public static MetierException commandeNonReceptionnable(StatutCommande statut) {
        return new MetierException(HttpStatus.CONFLICT, "COMMANDE_NON_RECEPTIONNABLE",
                "Réception impossible : la commande est au statut " + statut + ".");
    }

    public static MetierException pieceHorsCommande(Long pieceId) {
        return new MetierException(HttpStatus.CONFLICT, "PIECE_HORS_COMMANDE",
                "La pièce " + pieceId + " ne fait pas partie de cette commande.");
    }

    public static MetierException quantiteRecueExcessive(int attendue, int recue) {
        return new MetierException(HttpStatus.CONFLICT, "QUANTITE_RECUE_EXCESSIVE",
                "Quantité reçue supérieure à la quantité attendue : attendue " + attendue + ", reçue " + recue + ".");
    }

    public static MetierException modificationSimultanee() {
        return new MetierException(HttpStatus.CONFLICT, "MODIFICATION_SIMULTANEE",
                "Cette donnée vient d'être modifiée par quelqu'un d'autre : rechargez-la.");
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
