package ma.gmao.maintenance.dto;

import java.util.Set;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

/** Liste complète des techniciens affectés après l'opération ; priorité absente : inchangée. */
public record PlanificationRequete(
        @NotEmpty(message = "Au moins un technicien doit être affecté.")
        Set<@NotBlank(message = "L'identifiant du technicien est obligatoire.") String> technicienIds,

        @Min(value = 1, message = PRIORITE_INVALIDE)
        @Max(value = 3, message = PRIORITE_INVALIDE)
        Integer priorite) {

    static final String PRIORITE_INVALIDE = "La priorité doit être 1 (urgente), 2 (normale) ou 3 (basse).";
}
