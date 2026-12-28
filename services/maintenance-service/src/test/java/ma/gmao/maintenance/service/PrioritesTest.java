package ma.gmao.maintenance.service;

import static org.assertj.core.api.Assertions.assertThat;

import ma.gmao.maintenance.entity.Gravite;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PrioritesTest {

    @ParameterizedTest
    @CsvSource({"1, FAIBLE, 1", "2, MOYENNE, 2", "3, FAIBLE, 3", "3, ELEVEE, 2", "2, ELEVEE, 1", "1, ELEVEE, 1"})
    void priorite_estLaCriticiteRemonteeDUnNiveauSiGraviteElevee(int criticite, Gravite gravite, int priorite) {
        assertThat(Priorites.calculer(criticite, gravite)).isEqualTo(priorite);
    }
}
