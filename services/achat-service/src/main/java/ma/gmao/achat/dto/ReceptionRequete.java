package ma.gmao.achat.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

public record ReceptionRequete(
        @NotEmpty(message = "La réception doit contenir au moins une pièce.")
        List<@Valid @NotNull Ligne> lignes) {

    public record Ligne(
            @NotNull(message = "La pièce est obligatoire.")
            Long pieceId,

            @NotNull(message = "La quantité reçue est obligatoire.")
            @Min(value = 1, message = "La quantité reçue doit être d'au moins 1.")
            Integer quantiteRecue) {
    }
}
