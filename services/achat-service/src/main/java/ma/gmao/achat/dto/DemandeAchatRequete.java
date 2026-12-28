package ma.gmao.achat.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/** Demande saisie à la main ; prix et délai sont repris de la fiche de la pièce par l'écran. */
public record DemandeAchatRequete(
        @NotNull(message = "La pièce est obligatoire.")
        Long pieceId,

        @NotNull(message = "Le fournisseur est obligatoire.")
        Long fournisseurId,

        @NotNull(message = "La quantité est obligatoire.")
        @Min(value = 1, message = "La quantité doit être d'au moins 1.")
        Integer quantite,

        @NotNull(message = "Le prix unitaire est obligatoire.")
        @PositiveOrZero(message = "Le prix unitaire ne peut pas être négatif.")
        @Digits(integer = 10, fraction = 2, message = "Le prix unitaire a au plus 2 décimales.")
        BigDecimal prixUnitaire,

        @NotNull(message = "Le délai d'approvisionnement est obligatoire.")
        @Min(value = 0, message = "Le délai d'approvisionnement ne peut pas être négatif.")
        Integer delaiApproJours) {
}
