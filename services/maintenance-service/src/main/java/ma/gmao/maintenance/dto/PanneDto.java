package ma.gmao.maintenance.dto;

import java.time.Instant;

import ma.gmao.maintenance.entity.Gravite;

public record PanneDto(Long id, Long equipementId, String description, Gravite gravite, boolean avecArret,
                       Instant dateDeclaration, String declarantId) {
}
