package ma.gmao.batch.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ParametreRequete(
        @NotBlank(message = "La clé est obligatoire.")
        String cle,

        @NotBlank(message = "La valeur est obligatoire.")
        @Size(max = 60, message = "La valeur ne doit pas dépasser 60 caractères.")
        String valeur) {
}
