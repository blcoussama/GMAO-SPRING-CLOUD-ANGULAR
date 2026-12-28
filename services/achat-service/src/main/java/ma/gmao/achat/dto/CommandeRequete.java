package ma.gmao.achat.dto;

import java.util.Set;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

/** Demandes validées d'un même fournisseur à regrouper. */
public record CommandeRequete(
        @NotEmpty(message = "La commande doit regrouper au moins une demande d'achat.")
        Set<@NotNull Long> demandeAchatIds) {
}
