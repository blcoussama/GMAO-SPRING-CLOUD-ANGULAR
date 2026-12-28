package ma.gmao.stock.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import ma.gmao.stock.entity.ClasseAbc;
import ma.gmao.stock.entity.EtatDormance;

/** Résultats du calcul mensuel, envoyés par le Batch Service. */
public record ParametresCalculRequete(
        @NotNull(message = "La période est obligatoire.")
        @Pattern(regexp = "\\d{4}-(0[1-9]|1[0-2])", message = "La période doit être un mois, par exemple 2027-01.")
        String periode,

        @NotNull(message = "La liste des pièces est obligatoire.")
        List<@Valid @NotNull Ligne> pieces) {

    /** Seuils absents : moins de 3 mois d'historique, les seuils actuels sont gardés. */
    public record Ligne(
            @NotNull Long pieceId,
            @NotNull ClasseAbc classeAbc,
            @NotNull @Min(1) @Max(3) Integer criticite,
            @NotNull EtatDormance etatDormance,
            @Min(0) Integer stockMin,
            @Min(0) Integer stockMax) {
    }
}
