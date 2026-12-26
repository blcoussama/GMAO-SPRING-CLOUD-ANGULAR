package ma.gmao.stock.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/** Données du catalogue ; les seuils et les quantités ne se modifient pas ici. */
public record PieceModificationRequete(
        @NotBlank(message = "La référence est obligatoire.")
        @Size(max = 50, message = "La référence ne doit pas dépasser 50 caractères.")
        String reference,

        @NotBlank(message = "La désignation est obligatoire.")
        @Size(max = 200, message = "La désignation ne doit pas dépasser 200 caractères.")
        String designation,

        @NotBlank(message = "L'unité est obligatoire.")
        @Size(max = 20, message = "L'unité ne doit pas dépasser 20 caractères.")
        String unite,

        @NotNull(message = "Le prix unitaire est obligatoire.")
        @PositiveOrZero(message = "Le prix unitaire ne peut pas être négatif.")
        @Digits(integer = 10, fraction = 2, message = "Le prix unitaire doit avoir au plus 2 décimales.")
        BigDecimal prixUnitaire,

        @NotNull(message = "Le fournisseur principal est obligatoire.")
        Long fournisseurId,

        @NotNull(message = "Le délai d'approvisionnement est obligatoire.")
        @PositiveOrZero(message = "Le délai d'approvisionnement ne peut pas être négatif.")
        Integer delaiAppro) {
}
