package ma.gmao.achat.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Décision du magasinier ; motif obligatoire pour un rejet, quantité obligatoire pour une modification. */
public record DecisionDemandeAchatRequete(
        @NotNull(message = "L'action est obligatoire.")
        Action action,

        @Min(value = 1, message = "La quantité doit être d'au moins 1.")
        Integer quantite,

        @Size(max = 1000, message = "Le motif ne doit pas dépasser 1000 caractères.")
        String motifRejet) {

    public enum Action {
        VALIDER, MODIFIER, REJETER
    }
}
