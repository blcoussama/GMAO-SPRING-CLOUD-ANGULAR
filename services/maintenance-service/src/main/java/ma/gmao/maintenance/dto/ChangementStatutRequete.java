package ma.gmao.maintenance.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ma.gmao.maintenance.entity.StatutOT;

/** Cibles acceptées : EN_DIAGNOSTIC, EN_REPARATION et TERMINE. */
public record ChangementStatutRequete(
        @NotNull(message = "Le statut est obligatoire.")
        StatutOT statut,

        @Size(max = 1000, message = "Le commentaire ne doit pas dépasser 1000 caractères.")
        String commentaire) {
}
