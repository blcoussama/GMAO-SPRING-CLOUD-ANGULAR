package ma.gmao.maintenance.entity;

import java.util.Set;

/** Statuts d'un ordre de travail, du signalement à la clôture. */
public enum StatutOT {
    CREE, PLANIFIE, EN_DIAGNOSTIC, EN_ATTENTE_PIECE, EN_REPARATION, TERMINE, CLOTURE, ANNULE;

    private static final Set<StatutOT> FINIS = Set.of(TERMINE, CLOTURE, ANNULE);

    /** Un OT est en cours tant qu'il n'est ni terminé, ni clôturé, ni annulé. */
    public boolean estEnCours() {
        return !FINIS.contains(this);
    }

    public static Set<StatutOT> finis() {
        return FINIS;
    }
}
