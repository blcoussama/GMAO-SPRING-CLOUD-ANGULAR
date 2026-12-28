package ma.gmao.analytics.dto;

import java.time.LocalDate;
import java.util.List;

/** Durées en minutes ; un indicateur sans panne est null. */
public record TempsArretDto(LocalDate debut, LocalDate fin, Regroupement regroupement, Decomposition global,
                            List<Groupe> groupes, List<Fait> ots) {

    public record Decomposition(int nbPannesAvecArret, long priseEnChargeMinutes, long diagnosticMinutes,
                                long attentePieceMinutes, long reparationMinutes, long totalMinutes,
                                Double partAttentePiece, Long mttrMinutes, Long mtbfMinutes) {
    }

    public record Groupe(String cle, String libelle, int nbPannesAvecArret, long priseEnChargeMinutes,
                         long diagnosticMinutes, long attentePieceMinutes, long reparationMinutes, long totalMinutes,
                         Double partAttentePiece, Long mttrMinutes, Long mtbfMinutes) {

        public static Groupe de(String cle, String libelle, Decomposition mesures) {
            return new Groupe(cle, libelle, mesures.nbPannesAvecArret(), mesures.priseEnChargeMinutes(),
                    mesures.diagnosticMinutes(), mesures.attentePieceMinutes(), mesures.reparationMinutes(),
                    mesures.totalMinutes(), mesures.partAttentePiece(), mesures.mttrMinutes(),
                    mesures.mtbfMinutes());
        }
    }

    /** termine est faux tant que l'OT n'est pas terminé : les durées sont arrêtées à maintenant. */
    public record Fait(Long otId, Long equipementId, Long atelierId, LocalDate date, long priseEnChargeMinutes,
                       long diagnosticMinutes, long attentePieceMinutes, long reparationMinutes, long totalMinutes,
                       boolean termine) {
    }
}
