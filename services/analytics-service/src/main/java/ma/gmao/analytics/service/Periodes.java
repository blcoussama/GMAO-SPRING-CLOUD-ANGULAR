package ma.gmao.analytics.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;

/** Un jour et un mois commencent à minuit au Maroc ; les dates sont enregistrées en UTC. */
public final class Periodes {

    public static final ZoneId FUSEAU = ZoneId.of("Africa/Casablanca");

    private Periodes() {
    }

    public static YearMonth mois(Instant date) {
        return YearMonth.from(date.atZone(FUSEAU));
    }

    public static LocalDate jour(Instant date) {
        return LocalDate.ofInstant(date, FUSEAU);
    }

    public static Instant debut(LocalDate jour) {
        return jour.atStartOfDay(FUSEAU).toInstant();
    }
}
