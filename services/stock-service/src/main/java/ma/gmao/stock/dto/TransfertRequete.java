package ma.gmao.stock.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Quantité à déplacer vers la réservation d'un OT plus prioritaire. */
public record TransfertRequete(
        @NotNull(message = "La réservation cible est obligatoire.")
        Long reservationCibleId,

        @NotNull(message = "La quantité est obligatoire.")
        @Min(value = 1, message = "La quantité doit être d'au moins 1.")
        Integer quantite) {
}
