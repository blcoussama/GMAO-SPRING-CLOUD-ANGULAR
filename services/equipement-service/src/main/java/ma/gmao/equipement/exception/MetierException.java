package ma.gmao.equipement.exception;

import org.springframework.http.HttpStatus;

/** Demande refusée par une règle de gestion : statut HTTP, code du contrat d'API et message en français. */
public class MetierException extends RuntimeException {

    private final HttpStatus statut;
    private final String code;

    private MetierException(HttpStatus statut, String code, String message) {
        super(message);
        this.statut = statut;
        this.code = code;
    }

    public static MetierException equipementIntrouvable(Long id) {
        return new MetierException(HttpStatus.NOT_FOUND, "EQUIPEMENT_INTROUVABLE",
                "Aucun équipement ne porte l'identifiant " + id + ".");
    }

    public static MetierException atelierIntrouvable(Long id) {
        return new MetierException(HttpStatus.NOT_FOUND, "ATELIER_INTROUVABLE",
                "Aucun atelier ne porte l'identifiant " + id + ".");
    }

    public static MetierException codeDejaUtilise(String code) {
        return new MetierException(HttpStatus.CONFLICT, "CODE_EQUIPEMENT_DEJA_UTILISE",
                "Un autre équipement porte déjà le code « " + code + " ».");
    }

    public static MetierException equipementDejaArchive() {
        return new MetierException(HttpStatus.CONFLICT, "EQUIPEMENT_ARCHIVE", "L'équipement est déjà archivé.");
    }

    public HttpStatus getStatut() {
        return statut;
    }

    public String getCode() {
        return code;
    }
}
