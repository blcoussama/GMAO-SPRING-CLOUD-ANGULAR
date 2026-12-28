package ma.gmao.achat.messaging;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import ma.gmao.achat.messaging.CommandeFournisseur.Confirmation;
import ma.gmao.achat.messaging.CommandeFournisseur.Envoi;
import ma.gmao.achat.messaging.CommandeFournisseur.Ligne;
import org.junit.jupiter.api.Test;

class SimulateurFournisseurTest {

    @Test
    void confirmation_prendLePlusLongDelaiDesPieces() {
        Confirmation confirmation = SimulateurFournisseur.repondre(new Envoi(UUID.randomUUID(), Instant.now(), 42L,
                "CMD-0042", 3L, Instant.now(), List.of(new Ligne(12L, 4, BigDecimal.TEN, 2),
                new Ligne(15L, 1, BigDecimal.ONE, 9))));
        assertThat(confirmation.commandeId()).isEqualTo(42);
        assertThat(confirmation.dateLivraisonPrevue())
                .isEqualTo(LocalDate.now(ZoneId.of("Africa/Casablanca")).plusDays(9));
    }
}
