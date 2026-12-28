package ma.gmao.maintenance.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ma.gmao.maintenance.entity.Gravite;

/** Panne signalée sur un équipement. */
public record PanneRequete(
        @NotNull(message = "L'équipement est obligatoire.")
        Long equipementId,

        @NotBlank(message = "La description est obligatoire.")
        @Size(max = 2000, message = "La description ne doit pas dépasser 2000 caractères.")
        String description,

        @NotNull(message = "La gravité est obligatoire.")
        Gravite gravite,

        @NotNull(message = "Indiquez si l'équipement est arrêté.")
        Boolean avecArret) {
}
