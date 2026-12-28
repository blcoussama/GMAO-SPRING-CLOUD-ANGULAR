package ma.gmao.analytics.export;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Conversions communes aux rapports, et écriture des nombres à la française. */
final class Nombres {

    private static final BigDecimal MINUTES_PAR_HEURE = BigDecimal.valueOf(60);

    private Nombres() {
    }

    static BigDecimal heures(Long minutes) {
        return minutes == null ? null
                : BigDecimal.valueOf(minutes).divide(MINUTES_PAR_HEURE, 1, RoundingMode.HALF_UP);
    }

    static BigDecimal pourcentage(Double taux) {
        return taux == null ? null : BigDecimal.valueOf(taux * 100).setScale(1, RoundingMode.HALF_UP);
    }

    /** Sans séparateur de milliers : un tableur lit la valeur comme un nombre. */
    static String pourTableur(Number nombre) {
        return nombre.toString().replace('.', ',');
    }

    static String pourLecture(Number nombre) {
        DecimalFormatSymbols symboles = DecimalFormatSymbols.getInstance(Locale.FRANCE);
        // Espace insécable simple : l'espace fine n'existe pas dans les polices standard d'un PDF
        symboles.setGroupingSeparator('\u00a0');
        int decimales = nombre instanceof BigDecimal decimal ? Math.max(0, decimal.scale()) : 0;
        DecimalFormat format = new DecimalFormat("#,##0", symboles);
        format.setMinimumFractionDigits(decimales);
        format.setMaximumFractionDigits(decimales);
        return format.format(nombre);
    }
}
