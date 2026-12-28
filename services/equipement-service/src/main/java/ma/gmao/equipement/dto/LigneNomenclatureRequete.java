package ma.gmao.equipement.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Pièce à ajouter à la nomenclature ; pieceId n'est pas vérifié auprès du Stock Service. */
public record LigneNomenclatureRequete(
        @NotNull(message = "La pièce est obligatoire.")
        Long pieceId,

        @NotNull(message = "La quantité montée est obligatoire.")
        @Min(value = 1, message = "La quantité montée doit être d'au moins 1.")
        Integer quantiteMontee) {
}
