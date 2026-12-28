package ma.gmao.batch.calcul;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import ma.gmao.batch.entity.ClasseAbc;

/** Étape 1 : quelles pièces représentent le plus d'argent consommé. */
public final class ClassificationAbc {

    private static final BigDecimal CENT = BigDecimal.valueOf(100);

    private ClassificationAbc() {
    }

    /**
     * Pourcentage cumulé de chaque pièce consommée, de la plus grosse valeur à la plus petite. Une pièce jamais
     * consommée est absente du résultat.
     */
    public static Map<Long, Double> pourcentagesCumules(Map<Long, BigDecimal> valeurs) {
        List<Map.Entry<Long, BigDecimal>> triees = valeurs.entrySet().stream()
                .filter(valeur -> valeur.getValue().signum() > 0)
                .sorted(Map.Entry.<Long, BigDecimal>comparingByValue(Comparator.reverseOrder())
                        .thenComparing(Map.Entry.comparingByKey()))
                .toList();
        BigDecimal total = triees.stream().map(Map.Entry::getValue).reduce(BigDecimal.ZERO, BigDecimal::add);
        Map<Long, Double> pourcentages = new LinkedHashMap<>();
        BigDecimal cumul = BigDecimal.ZERO;
        for (Map.Entry<Long, BigDecimal> piece : triees) {
            cumul = cumul.add(piece.getValue());
            pourcentages.put(piece.getKey(),
                    cumul.multiply(CENT).divide(total, 6, RoundingMode.HALF_UP).doubleValue());
        }
        return pourcentages;
    }

    /** pourcentageCumule est null pour une pièce jamais consommée. */
    public static ClasseAbc classer(Double pourcentageCumule, Reglages reglages) {
        if (pourcentageCumule == null || pourcentageCumule > reglages.limiteB()) {
            return ClasseAbc.C;
        }
        return pourcentageCumule <= reglages.limiteA() ? ClasseAbc.A : ClasseAbc.B;
    }
}
