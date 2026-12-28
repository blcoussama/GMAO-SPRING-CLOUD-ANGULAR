package ma.gmao.maintenance.dto;

import java.time.Instant;
import java.util.List;

import ma.gmao.maintenance.entity.StatutOT;
import ma.gmao.maintenance.entity.TypeOT;

/** Ligne d'une liste d'OT. */
public record OtResumeDto(Long id, String numero, TypeOT type, Long equipementId, Long panneId, int priorite,
                          StatutOT statut, List<String> technicienIds, Instant dateCreation, Instant dateCloture) {
}
