package ma.gmao.batch.calcul;

import java.time.Instant;

import ma.gmao.batch.entity.DonneesPiece;
import ma.gmao.batch.entity.EtatDormance;

/** Repère les pièces qui restent sur l'étagère sans servir. */
public final class CalculDormance {

    private CalculDormance() {
    }

    /**
     * Seules les pièces en stock et au magasin depuis assez longtemps sont jugées. Sans sortie depuis la limite :
     * dormante, ou stock stratégique si elle est montée sur un équipement critique.
     *
     * @param limite    date de début de la durée de dormance (12 mois par défaut)
     * @param nbSorties nombre de sorties pour OT sur la période analysée
     */
    public static EtatDormance evaluer(DonneesPiece piece, Instant limite, int nbSorties, int rotationLenteMax) {
        boolean jugee = piece.getQuantitePhysique() > 0 && piece.getDatePremiereEntree() != null
                && !piece.getDatePremiereEntree().isAfter(limite);
        if (!jugee) {
            return EtatDormance.ACTIVE;
        }
        Instant derniereSortie = piece.getDateDerniereSortieOt();
        if (derniereSortie == null || derniereSortie.isBefore(limite)) {
            return piece.isDansNomenclature() && piece.getCriticite() == 1
                    ? EtatDormance.STRATEGIQUE : EtatDormance.DORMANTE;
        }
        return nbSorties <= rotationLenteMax ? EtatDormance.ROTATION_LENTE : EtatDormance.ACTIVE;
    }
}
