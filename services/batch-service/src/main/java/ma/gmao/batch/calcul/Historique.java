package ma.gmao.batch.calcul;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import ma.gmao.batch.entity.ConsommationMensuelle;

/** Consommation mensuelle de toutes les pièces sur la période analysée. */
public class Historique {

    /** Un mois commence et finit à minuit au Maroc. */
    public static final ZoneId FUSEAU = ZoneId.of("Africa/Casablanca");

    private final YearMonth fin;
    private final int periodeMois;
    private final Map<Long, Map<YearMonth, ConsommationMensuelle>> parPiece;

    public Historique(YearMonth fin, int periodeMois, List<ConsommationMensuelle> consommations) {
        this.fin = fin;
        this.periodeMois = periodeMois;
        this.parPiece = consommations.stream().collect(Collectors.groupingBy(ConsommationMensuelle::getPieceId,
                Collectors.toMap(ConsommationMensuelle::getMois, Function.identity())));
    }

    public static YearMonth debut(YearMonth fin, int periodeMois) {
        return fin.minusMonths(periodeMois - 1L);
    }

    /** Mois d'historique disponibles depuis la première entrée au magasin, au plus la période analysée. */
    public int moisDisponibles(Instant premiereEntree) {
        if (premiereEntree == null) {
            return 0;
        }
        long mois = ChronoUnit.MONTHS.between(YearMonth.from(premiereEntree.atZone(FUSEAU)), fin) + 1;
        return (int) Math.clamp(mois, 0, periodeMois);
    }

    /** Totaux des derniers mois ; un mois sans mouvement vaut 0. */
    public List<Integer> quantites(Long pieceId, int mois) {
        Map<YearMonth, ConsommationMensuelle> consommations = parPiece.getOrDefault(pieceId, Map.of());
        return IntStream.range(0, mois)
                .mapToObj(i -> consommations.get(fin.minusMonths(i)))
                .map(consommation -> consommation == null ? 0 : consommation.getQuantite())
                .toList();
    }

    /** Consommation réelle × prix actuel ; jamais négative. */
    public BigDecimal valeur(Long pieceId, BigDecimal prixUnitaire) {
        int quantite = Math.max(0, quantites(pieceId, periodeMois).stream().mapToInt(Integer::intValue).sum());
        return prixUnitaire.multiply(BigDecimal.valueOf(quantite));
    }

    public int nbSorties(Long pieceId) {
        return parPiece.getOrDefault(pieceId, Map.of()).values().stream()
                .mapToInt(ConsommationMensuelle::getNbSorties).sum();
    }
}
