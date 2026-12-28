package ma.gmao.achat.dto;

import jakarta.validation.constraints.Size;

public record AnnulationCommandeRequete(
        @Size(max = 1000, message = "Le motif ne doit pas dépasser 1000 caractères.")
        String motif) {
}
