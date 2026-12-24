package ma.gmao.equipement.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Données saisies pour créer ou modifier un équipement (le statut n'en fait pas partie). */
public record EquipementRequete(
        @NotBlank(message = "Le code est obligatoire.")
        @Size(max = 30, message = "Le code ne doit pas dépasser 30 caractères.")
        String code,

        @NotBlank(message = "La désignation est obligatoire.")
        @Size(max = 150, message = "La désignation ne doit pas dépasser 150 caractères.")
        String designation,

        @NotNull(message = "L'atelier est obligatoire.")
        Long atelierId,

        @Size(max = 100, message = "Le fabricant ne doit pas dépasser 100 caractères.")
        String fabricant,

        LocalDate dateMiseEnService,

        @NotNull(message = "La criticité est obligatoire.")
        @Min(value = 1, message = CRITICITE_INVALIDE)
        @Max(value = 3, message = CRITICITE_INVALIDE)
        Integer criticite) {

    public static final String CRITICITE_INVALIDE =
            "La criticité doit être 1 (critique), 2 (importante) ou 3 (secondaire).";
}
