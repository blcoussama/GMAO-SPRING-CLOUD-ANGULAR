package ma.gmao.analytics.entity;

import java.time.YearMonth;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/** Un mois est enregistré en texte (2026-12) : l'ordre alphabétique est l'ordre du temps. */
@Converter(autoApply = true)
public class MoisConverter implements AttributeConverter<YearMonth, String> {

    @Override
    public String convertToDatabaseColumn(YearMonth mois) {
        return mois == null ? null : mois.toString();
    }

    @Override
    public YearMonth convertToEntityAttribute(String valeur) {
        return valeur == null ? null : YearMonth.parse(valeur);
    }
}
