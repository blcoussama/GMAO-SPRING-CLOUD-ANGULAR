package ma.gmao.maintenance.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CompteRenduRequete(
        @NotBlank(message = "La cause est obligatoire.")
        @Size(max = 2000, message = "La cause ne doit pas dépasser 2000 caractères.")
        String cause,

        @NotBlank(message = "Les actions menées sont obligatoires.")
        @Size(max = 4000, message = "Les actions ne doivent pas dépasser 4000 caractères.")
        String actions) {
}
