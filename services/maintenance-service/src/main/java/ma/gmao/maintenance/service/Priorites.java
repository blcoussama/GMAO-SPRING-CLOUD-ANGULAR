package ma.gmao.maintenance.service;

import ma.gmao.maintenance.entity.Gravite;

/** Priorité d'un OT : 1 = urgente, 2 = normale, 3 = basse. */
final class Priorites {

    /** Criticité inconnue : l'Equipement Service ne répond pas. */
    static final int PAR_DEFAUT = 2;

    private Priorites() {
    }

    /** Égale à la criticité de l'équipement ; une gravité élevée la remonte d'un niveau. */
    static int calculer(int criticite, Gravite gravite) {
        return gravite == Gravite.ELEVEE ? Math.max(1, criticite - 1) : criticite;
    }
}
