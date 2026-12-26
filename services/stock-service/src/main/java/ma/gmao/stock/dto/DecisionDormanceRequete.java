package ma.gmao.stock.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import ma.gmao.stock.entity.TypeDecision;

/** Décision sur une pièce dormante ; la quantité est exigée pour un retour fournisseur ou une mise au rebut. */
public record DecisionDormanceRequete(
        @NotNull(message = "La décision est obligatoire.")
        TypeDecision decision,

        @NotBlank(message = "Le motif est obligatoire.")
        @Size(max = 1000, message = "Le motif ne doit pas dépasser 1000 caractères.")
        String motif,

        @Positive(message = "La quantité doit être au moins 1.")
        Integer quantite) {
}
