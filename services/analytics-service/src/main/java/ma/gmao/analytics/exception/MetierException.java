package ma.gmao.analytics.exception;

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

    public static MetierException periodeInvalide() {
        return new MetierException(HttpStatus.BAD_REQUEST, "PERIODE_INVALIDE",
                "Le début de la période doit être avant sa fin.");
    }

    public static MetierException modificationSimultanee() {
        return new MetierException(HttpStatus.CONFLICT, "MODIFICATION_SIMULTANEE",
                "Les indicateurs viennent d'être mis à jour : rechargez-les.");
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
