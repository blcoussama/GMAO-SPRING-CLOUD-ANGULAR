package ma.gmao.stock.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Pièces remises au technicien ; motif obligatoire au-delà de la quantité réservée. */
public record SortieRequete(
        @NotNull(message = "La quantité est obligatoire.")
        @Min(value = 1, message = "La quantité doit être d'au moins 1.")
        Integer quantite,

        @Size(max = 1000, message = "Le motif ne doit pas dépasser 1000 caractères.")
        String motif) {
}
