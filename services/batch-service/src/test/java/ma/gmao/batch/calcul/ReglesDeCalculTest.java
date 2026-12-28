package ma.gmao.batch.calcul;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import ma.gmao.batch.calcul.CalculSeuils.Seuils;
import ma.gmao.batch.entity.ClasseAbc;
import ma.gmao.batch.entity.DonneesPiece;
import ma.gmao.batch.entity.EtatDormance;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Exemples chiffrés : classes ABC, seuils et dormance. */
class ReglesDeCalculTest {

    private static final YearMonth DECEMBRE = YearMonth.of(2026, 12);
    private static final Instant LIMITE = Instant.parse("2026-01-01T00:00:00Z");
    private static final Instant ANCIENNE = Instant.parse("2025-03-01T00:00:00Z");
    private static final Instant RECENTE = Instant.parse("2026-06-01T00:00:00Z");

    private final Reglages reglages = new Reglages(12, 3, 80, 95, Map.of(), 30, 12, 2);

    /** Moteur 40 %, réducteur 65 %, garniture 77 %, roulement 86,6 %, courroie 92,6 %, visserie 97 %, joint 100 %. */
    @Test
    void classification_suitLePourcentageCumule() {
        Map<Long, BigDecimal> valeurs = new LinkedHashMap<>();
        List.of(3000, 40_000, 4400, 25_000, 6000, 12_000, 9600, 0)
                .forEach(valeur -> valeurs.put(valeurs.size() + 1L, BigDecimal.valueOf(valeur)));

        Map<Long, Double> cumules = ClassificationAbc.pourcentagesCumules(valeurs);

        assertThat(cumules).containsExactly(Map.entry(2L, 40.0), Map.entry(4L, 65.0), Map.entry(6L, 77.0),
                Map.entry(7L, 86.6), Map.entry(5L, 92.6), Map.entry(3L, 97.0), Map.entry(1L, 100.0));
        assertThat(cumules.values().stream().map(pourcentage -> ClassificationAbc.classer(pourcentage, reglages)))
                .containsExactly(ClasseAbc.A, ClasseAbc.A, ClasseAbc.A, ClasseAbc.B, ClasseAbc.B, ClasseAbc.C,
                        ClasseAbc.C);
        assertThat(ClassificationAbc.classer(cumules.get(8L), reglages)).isEqualTo(ClasseAbc.C);
    }

    /** 120 roulements en 12 mois, σ ≈ 0,6 par jour, livraison en 16 jours, z = 2,05 : seuils 11 et 21. */
    @Test
    void seuils_duRoulement() {
        List<Integer> mois = List.of(13, 7, 13, 7, 13, 7, 13, 7, 14, 6, 14, 6);
        assertThat(CalculSeuils.ecartTypeJournalier(mois)).isBetween(0.60, 0.62);
        assertThat(CalculSeuils.calculer(mois, DECEMBRE, 16, 2.05, 30, 0)).isEqualTo(new Seuils(11, 21));
    }

    @Test
    void seuils_dUnePieceJamaisConsommee_valentZeroSaufSiElleEstCritique() {
        List<Integer> aucune = List.of(0, 0, 0);
        assertThat(CalculSeuils.calculer(aucune, DECEMBRE, 10, 2.33, 30, 0)).isEqualTo(new Seuils(0, 0));
        assertThat(CalculSeuils.calculer(aucune, DECEMBRE, 10, 2.33, 30, 1)).isEqualTo(new Seuils(1, 1));
    }

    @Test
    void historique_compteLesMoisDepuisLaPremiereEntree() {
        Historique historique = new Historique(DECEMBRE, 12, List.of());
        assertThat(historique.moisDisponibles(null)).isZero();
        assertThat(historique.moisDisponibles(Instant.parse("2026-11-15T10:00:00Z"))).isEqualTo(2);
        assertThat(historique.moisDisponibles(Instant.parse("2020-01-01T10:00:00Z"))).isEqualTo(12);
        assertThat(historique.moisDisponibles(Instant.parse("2027-01-05T10:00:00Z"))).isZero();
    }

    @ParameterizedTest
    @CsvSource({
            "5, ancienne, , 0, 3, false, DORMANTE",
            "5, ancienne, ancienne, 0, 2, true, DORMANTE",
            "5, ancienne, , 0, 1, true, STRATEGIQUE",
            "5, ancienne, recente, 2, 3, false, ROTATION_LENTE",
            "5, ancienne, recente, 3, 3, false, ACTIVE",
            "0, ancienne, , 0, 3, false, ACTIVE",
            "5, recente, , 0, 3, false, ACTIVE"})
    void dormance(int quantite, String entree, String sortie, int nbSorties, int criticite, boolean nomenclature,
                  EtatDormance attendu) {
        DonneesPiece piece = new DonneesPiece(1L, 1L, BigDecimal.TEN, 5, quantite, date(entree), date(sortie), false,
                criticite, nomenclature);
        assertThat(CalculDormance.evaluer(piece, LIMITE, nbSorties, 2)).isEqualTo(attendu);
    }

    private static Instant date(String nom) {
        return nom == null ? null : "ancienne".equals(nom) ? ANCIENNE : RECENTE;
    }
}
