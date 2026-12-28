package ma.gmao.batch.exception;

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

    public static MetierException calculDejaEnCours() {
        return new MetierException(HttpStatus.CONFLICT, "CALCUL_DEJA_EN_COURS",
                "Un calcul mensuel est déjà en cours.", Map.of());
    }

    public static MetierException parametreInconnu(String cle) {
        return new MetierException(HttpStatus.NOT_FOUND, "PARAMETRE_INCONNU",
                "Le paramètre « " + cle + " » n'existe pas.", Map.of("cle", cle));
    }

    public static MetierException parametreInvalide(String cle, String raison) {
        return new MetierException(HttpStatus.BAD_REQUEST, "PARAMETRE_INVALIDE",
                "Le paramètre « " + cle + " » est invalide : " + raison, Map.of("cle", cle));
    }

    public static MetierException modificationSimultanee() {
        return new MetierException(HttpStatus.CONFLICT, "MODIFICATION_SIMULTANEE",
                "Cette donnée vient d'être modifiée par quelqu'un d'autre : rechargez-la.", Map.of());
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
