package ma.gmao.achat.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record FournisseurRequete(
        @NotBlank(message = "La raison sociale est obligatoire.")
        @Size(max = 150, message = "La raison sociale ne doit pas dépasser 150 caractères.")
        String raisonSociale,

        @NotBlank(message = "L'adresse e-mail est obligatoire.")
        @Email(message = "L'adresse e-mail n'est pas valide.")
        @Size(max = 254, message = "L'adresse e-mail est trop longue.")
        String email,

        @NotNull(message = "Le délai moyen est obligatoire.")
        @Min(value = 0, message = "Le délai moyen ne peut pas être négatif.")
        Integer delaiMoyen) {
}
