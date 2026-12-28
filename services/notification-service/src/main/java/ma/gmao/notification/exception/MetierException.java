package ma.gmao.notification.exception;

import java.util.Map;

import org.springframework.http.HttpStatus;

/** Demande refusée : statut HTTP, code du contrat d'API et message en français. */
public class MetierException extends RuntimeException {

    private final HttpStatus statut;
    private final String code;

    private MetierException(HttpStatus statut, String code, String message) {
        super(message);
        this.statut = statut;
        this.code = code;
    }

    /** Même réponse pour la notification d'un autre utilisateur : son existence n'est pas révélée. */
    public static MetierException notificationIntrouvable(Long id) {
        return new MetierException(HttpStatus.NOT_FOUND, "NOTIFICATION_INTROUVABLE",
                "Aucune de vos notifications ne porte l'identifiant " + id + ".");
    }

    public static MetierException modificationSimultanee() {
        return new MetierException(HttpStatus.CONFLICT, "MODIFICATION_SIMULTANEE",
                "Cette notification vient d'être modifiée : rechargez-la.");
    }

    public HttpStatus getStatut() {
        return statut;
    }

    public String getCode() {
        return code;
    }

    public Map<String, Object> getDetails() {
        return Map.of();
    }
}
