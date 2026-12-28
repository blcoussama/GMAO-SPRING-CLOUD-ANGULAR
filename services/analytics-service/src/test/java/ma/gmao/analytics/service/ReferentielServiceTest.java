package ma.gmao.analytics.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;

import ma.gmao.analytics.client.EquipementClient;
import ma.gmao.analytics.client.StockClient;
import ma.gmao.analytics.repository.PieceConnueRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionTemplate;

/** Lectures simultanées, chacune dans sa transaction, comme deux requêtes HTTP. */
@SpringBootTest
class ReferentielServiceTest {

    private static final long NOUVELLE = 900;

    @Autowired
    private ReferentielService referentiel;
    @Autowired
    private PieceConnueRepository pieces;
    @Autowired
    private TransactionTemplate transaction;
    @MockitoBean
    private StockClient stock;
    @MockitoBean
    private EquipementClient equipements;

    @BeforeEach
    @AfterEach
    void oublier() {
        pieces.deleteAll();
        ReflectionTestUtils.setField(referentiel, "piecesLues", Instant.MIN);
    }

    @Test
    void lecturesSimultanees_dUneNouvellePiece_reussissentToutes() {
        when(stock.lister(anyInt(), anyInt())).thenAnswer(appel -> {
            // Laisse aux autres lectures le temps d'arriver
            Thread.sleep(300);
            return new StockClient.Pieces(List.of(
                    new StockClient.Piece(NOUVELLE, "A", 1, "ACTIVE", BigDecimal.TEN)), new StockClient.Page(1));
        });

        List<CompletableFuture<ReferentielService.Pieces>> lectures = IntStream.range(0, 4)
                .mapToObj(i -> CompletableFuture.supplyAsync(() -> transaction.execute(etat -> referentiel.pieces())))
                .toList();

        assertThat(lectures).allSatisfy(lecture -> {
            assertThat(lecture.join().aJour()).isTrue();
            assertThat(lecture.join().liste()).singleElement()
                    .satisfies(piece -> assertThat(piece.getClasseAbc()).isEqualTo("A"));
        });
        verify(stock, times(1)).lister(anyInt(), anyInt());
    }
}
