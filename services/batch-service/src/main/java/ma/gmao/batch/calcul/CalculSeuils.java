package ma.gmao.batch.calcul;

import java.time.YearMonth;
import java.util.List;

/** Étape 3 : seuil min et seuil max d'une pièce, d'après sa consommation réelle. */
public final class CalculSeuils {

    /** Écart-type journalier déduit de l'écart-type des totaux mensuels. */
    private static final double RACINE_DE_30 = Math.sqrt(30);

    /** Évite d'arrondir 12,000000001 à 13 à cause du calcul en virgule flottante. */
    private static final double TOLERANCE = 1e-9;

    private CalculSeuils() {
    }

    public record Seuils(int min, int max) {
    }

    /**
     * Min = d × L + z × σ × √L ; Max = Min + d × T, arrondis à l'entier supérieur.
     *
     * @param consommations   total de chaque mois de la période, mois sans sortie compris
     * @param fin             dernier mois de la période
     * @param minimumGaranti  1 pour une pièce critique présente dans une nomenclature, sinon 0
     */
    public static Seuils calculer(List<Integer> consommations, YearMonth fin, int delaiAppro, double coefficientZ,
                                  int periodeRevueJours, int minimumGaranti) {
        int mois = consommations.size();
        long jours = 0;
        for (int i = 0; i < mois; i++) {
            jours += fin.minusMonths(i).lengthOfMonth();
        }
        double total = Math.max(0, consommations.stream().mapToInt(Integer::intValue).sum());
        double parJour = total / jours;
        double min = parJour * delaiAppro + coefficientZ * ecartTypeJournalier(consommations) * Math.sqrt(delaiAppro);
        double max = min + parJour * periodeRevueJours;
        int minArrondi = Math.max(minimumGaranti, arrondir(min));
        return new Seuils(minArrondi, Math.max(minArrondi, arrondir(max)));
    }

    static double ecartTypeJournalier(List<Integer> consommations) {
        double moyenne = consommations.stream().mapToInt(Integer::intValue).average().orElse(0);
        double variance = consommations.stream().mapToDouble(mois -> Math.pow(mois - moyenne, 2)).average().orElse(0);
        return Math.sqrt(variance) / RACINE_DE_30;
    }

    private static int arrondir(double valeur) {
        return (int) Math.ceil(valeur - TOLERANCE);
    }
}
