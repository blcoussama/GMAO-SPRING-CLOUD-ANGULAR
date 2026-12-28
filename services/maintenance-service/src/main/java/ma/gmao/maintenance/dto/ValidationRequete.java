package ma.gmao.maintenance.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Décision du responsable sur le compte rendu ; commentaire obligatoire pour un renvoi. */
public record ValidationRequete(
        @NotNull(message = "La décision est obligatoire.")
        Decision decision,

        @Size(max = 2000, message = "Le commentaire ne doit pas dépasser 2000 caractères.")
        String commentaire) {

    public enum Decision {
        VALIDER, RENVOYER
    }
}
