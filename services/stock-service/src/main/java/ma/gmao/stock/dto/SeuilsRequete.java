package ma.gmao.stock.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Seuils saisis à la main ; verrouillés, le calcul mensuel ne les change plus. */
public record SeuilsRequete(
        @NotNull(message = "Le seuil min est obligatoire.")
        @Min(value = 0, message = "Le seuil min ne peut pas être négatif.")
        Integer stockMin,

        @NotNull(message = "Le seuil max est obligatoire.")
        @Min(value = 0, message = "Le seuil max ne peut pas être négatif.")
        Integer stockMax,

        @NotNull(message = "Indiquez si les seuils sont verrouillés.")
        Boolean verrouilles) {
}
