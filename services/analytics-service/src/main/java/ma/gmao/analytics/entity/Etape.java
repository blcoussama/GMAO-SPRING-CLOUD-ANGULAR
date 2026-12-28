package ma.gmao.analytics.entity;

/** Étapes du temps d'arrêt : leur somme est toujours égale au temps d'arrêt total. */
public enum Etape {
    PRISE_EN_CHARGE, DIAGNOSTIC, ATTENTE_PIECE, REPARATION;

    /** Étape qui commence avec ce statut d'OT, ou null si le temps d'arrêt est fini. */
    public static Etape de(String statutOt) {
        return switch (statutOt) {
            case "CREE", "PLANIFIE" -> PRISE_EN_CHARGE;
            case "EN_DIAGNOSTIC" -> DIAGNOSTIC;
            case "EN_ATTENTE_PIECE" -> ATTENTE_PIECE;
            case "EN_REPARATION" -> REPARATION;
            default -> null;
        };
    }
}
