package ma.gmao.maintenance.dto;

import java.util.Set;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Intervention planifiée à l'avance, sans panne. */
public record OtPreventifRequete(
        @NotNull(message = "L'équipement est obligatoire.")
        Long equipementId,

        @NotBlank(message = "La description est obligatoire.")
        @Size(max = 2000, message = "La description ne doit pas dépasser 2000 caractères.")
        String description,

        @NotEmpty(message = "Au moins un technicien doit être affecté.")
        Set<@NotBlank(message = "L'identifiant du technicien est obligatoire.") String> technicienIds,

        @NotNull(message = "La priorité est obligatoire.")
        @Min(value = 1, message = PlanificationRequete.PRIORITE_INVALIDE)
        @Max(value = 3, message = PlanificationRequete.PRIORITE_INVALIDE)
        Integer priorite) {
}
