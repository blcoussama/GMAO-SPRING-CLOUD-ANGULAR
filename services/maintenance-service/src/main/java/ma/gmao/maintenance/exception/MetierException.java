package ma.gmao.maintenance.exception;

import java.util.Map;

import ma.gmao.maintenance.entity.OrdreTravail;
import ma.gmao.maintenance.entity.StatutOT;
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

    public static MetierException commentaireObligatoire() {
        return new MetierException(HttpStatus.BAD_REQUEST, "COMMENTAIRE_OBLIGATOIRE",
                "Un commentaire est obligatoire pour renvoyer un compte rendu.");
    }

    public static MetierException otNonAffecte() {
        return new MetierException(HttpStatus.FORBIDDEN, "OT_NON_AFFECTE",
                "Cet ordre de travail ne vous est pas affecté.");
    }

    public static MetierException equipementIntrouvable(Long id) {
        return new MetierException(HttpStatus.NOT_FOUND, "EQUIPEMENT_INTROUVABLE",
                "Aucun équipement ne porte l'identifiant " + id + ".");
    }

    public static MetierException otIntrouvable(Long id) {
        return new MetierException(HttpStatus.NOT_FOUND, "OT_INTROUVABLE",
                "Aucun ordre de travail ne porte l'identifiant " + id + ".");
    }

    public static MetierException technicienIntrouvable(String id) {
        return new MetierException(HttpStatus.NOT_FOUND, "TECHNICIEN_INTROUVABLE",
                "Aucun technicien ne porte l'identifiant " + id + ".");
    }

    public static MetierException pieceIntrouvable() {
        return new MetierException(HttpStatus.NOT_FOUND, "PIECE_INTROUVABLE",
                "Une des pièces demandées n'existe pas dans le catalogue : rien n'a été réservé.");
    }

    public static MetierException equipementArchive() {
        return new MetierException(HttpStatus.CONFLICT, "EQUIPEMENT_ARCHIVE",
                "L'équipement est archivé : aucune panne ne peut y être signalée.");
    }

    public static MetierException otDejaEnCours(OrdreTravail ot) {
        return new MetierException(HttpStatus.CONFLICT, "OT_DEJA_EN_COURS",
                "L'équipement a déjà un ordre de travail en cours : " + ot.getNumero() + ".",
                Map.of("otId", ot.getId(), "numero", ot.getNumero()));
    }

    public static MetierException statutIncompatible(StatutOT statut) {
        return new MetierException(HttpStatus.CONFLICT, "STATUT_OT_INCOMPATIBLE",
                "Action impossible : l'ordre de travail est au statut " + statut + ".");
    }

    public static MetierException transitionInterdite(StatutOT depuis, StatutOT vers) {
        return new MetierException(HttpStatus.CONFLICT, "TRANSITION_INTERDITE",
                "Passage impossible du statut " + depuis + " au statut " + vers + ".");
    }

    public static MetierException piecesManquantes() {
        return new MetierException(HttpStatus.CONFLICT, "PIECES_MANQUANTES",
                "La réparation ne peut pas commencer : une pièce demandée manque encore.");
    }

    public static MetierException compteRenduAbsent() {
        return new MetierException(HttpStatus.CONFLICT, "COMPTE_RENDU_ABSENT",
                "Le compte rendu doit être saisi avant de terminer l'ordre de travail.");
    }

    public static MetierException compteRenduValide() {
        return new MetierException(HttpStatus.CONFLICT, "COMPTE_RENDU_VALIDE",
                "Le compte rendu est déjà validé : il ne se modifie plus.");
    }

    public static MetierException modificationSimultanee() {
        return new MetierException(HttpStatus.CONFLICT, "MODIFICATION_SIMULTANEE",
                "L'ordre de travail vient d'être modifié par quelqu'un d'autre : rechargez-le.");
    }

    public static MetierException annuaireIndisponible() {
        return new MetierException(HttpStatus.SERVICE_UNAVAILABLE, "SERVICE_INDISPONIBLE",
                "L'annuaire des utilisateurs ne répond pas : réessayez dans un instant.");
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
