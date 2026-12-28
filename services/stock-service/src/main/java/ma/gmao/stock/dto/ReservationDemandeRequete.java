package ma.gmao.stock.dto;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

/** Pièces demandées pour un OT par le Maintenance Service. */
public record ReservationDemandeRequete(
        @NotNull(message = "L'identifiant de la demande est obligatoire.")
        UUID demandeId,

        @NotNull(message = "L'ordre de travail est obligatoire.")
        Long otId,

        @NotNull(message = "La priorité est obligatoire.")
        @Min(value = 1, message = PRIORITE_INVALIDE)
        @Max(value = 3, message = PRIORITE_INVALIDE)
        Integer priorite,

        @NotEmpty(message = "La demande doit contenir au moins une pièce.")
        List<@Valid @NotNull Ligne> lignes) {

    static final String PRIORITE_INVALIDE = "La priorité doit être 1 (urgente), 2 (normale) ou 3 (basse).";

    public record Ligne(
            @NotNull(message = "La pièce est obligatoire.")
            Long pieceId,

            @NotNull(message = "La quantité est obligatoire.")
            @Min(value = 1, message = "La quantité doit être d'au moins 1.")
            Integer quantite) {
    }
}
