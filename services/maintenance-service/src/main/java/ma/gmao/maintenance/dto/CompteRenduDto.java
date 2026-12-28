package ma.gmao.maintenance.dto;

import java.time.Instant;

import ma.gmao.maintenance.entity.StatutCompteRendu;

public record CompteRenduDto(Long id, String cause, String actions, Instant dateSaisie, StatutCompteRendu statut,
                             String commentaireRenvoi) {
}
