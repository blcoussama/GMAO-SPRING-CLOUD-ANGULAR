package ma.gmao.stock.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import ma.gmao.stock.entity.TypeMouvement;

/**
 * Mouvement saisi par le magasinier. Champs exigés selon le type, contrôlés par le service : quantite et otId
 * pour un retour, quantitePhysiqueComptee pour une correction, quantite pour les autres.
 */
public record MouvementRequete(
        @NotNull(message = "Le type de mouvement est obligatoire.")
        TypeMouvement type,

        @NotNull(message = "La pièce est obligatoire.")
        Long pieceId,

        @Positive(message = "La quantité doit être au moins 1.")
        Integer quantite,

        @PositiveOrZero(message = "La quantité comptée ne peut pas être négative.")
        Integer quantitePhysiqueComptee,

        Long otId,

        @NotBlank(message = "Le motif est obligatoire.")
        @Size(max = 1000, message = "Le motif ne doit pas dépasser 1000 caractères.")
        String motif) {
}
