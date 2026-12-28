package ma.gmao.maintenance.dto;

import java.time.Instant;

import ma.gmao.maintenance.entity.Gravite;
import ma.gmao.maintenance.entity.StatutOT;

/** Panne et son OT, pour l'historique d'un équipement. */
public record PanneResumeDto(Long panneId, Instant dateDeclaration, String description, Gravite gravite,
                             boolean avecArret, Long otId, String otNumero, StatutOT otStatut, Instant dateCloture) {
}
