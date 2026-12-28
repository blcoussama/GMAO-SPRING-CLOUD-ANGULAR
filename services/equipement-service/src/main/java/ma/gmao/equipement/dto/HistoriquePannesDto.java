package ma.gmao.equipement.dto;

import java.time.Instant;
import java.util.List;

/** Pannes d'un équipement ; disponible est faux et message rempli quand Maintenance ne répond pas. */
public record HistoriquePannesDto(boolean disponible, String message, List<Panne> pannes) {

    public record Panne(Long panneId, Instant dateDeclaration, String description, String gravite, boolean avecArret,
                        Long otId, String otNumero, String otStatut, Instant dateCloture) {
    }
}
