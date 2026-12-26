package ma.gmao.stock.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doAnswer;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;

import jakarta.persistence.EntityManager;
import ma.gmao.stock.dto.MouvementDto;
import ma.gmao.stock.dto.MouvementRequete;
import ma.gmao.stock.entity.Piece;
import ma.gmao.stock.entity.TypeMouvement;
import ma.gmao.stock.exception.MetierException;
import ma.gmao.stock.repository.MouvementRepository;
import ma.gmao.stock.repository.PieceRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.jdbc.JdbcTestUtils;

/** Deux saisies au même moment sur la même pièce : la seconde est relancée et voit le stock à jour. */
@SpringBootTest
class MouvementSimultaneTest {

    @Autowired
    private MouvementService service;
    @Autowired
    private MouvementRepository mouvements;
    @Autowired
    private EntityManager entites;
    @Autowired
    private JdbcTemplate jdbc;
    @MockitoSpyBean
    private PieceRepository pieces;

    private Long pieceId;

    @BeforeEach
    void preparer() {
        pieceId = pieces.save(new Piece("SIMUL-1", "Pièce de test", "pièce", BigDecimal.TEN, 1L, 5, 0, 10, "A-1"))
                .getId();
        service.enregistrer(new MouvementRequete(TypeMouvement.CORRECTION_INVENTAIRE, pieceId, null, 5, null,
                "Stock initial"), "magasinier-1");
    }

    /** Ces tests valident de vraies transactions : les données sont retirées à la main. */
    @AfterEach
    void nettoyer() {
        JdbcTestUtils.deleteFromTables(jdbc, "mouvement", "stock", "piece");
    }

    @Test
    void secondeSaisie_estRelanceeAvecLeStockAJour() {
        pendantLaProchaineLecture(rebut(2));

        MouvementDto mouvement = service.enregistrer(rebut(3), "magasinier-1");

        assertThat(mouvement.quantitePhysiqueApres()).isZero();
        assertThat(mouvements.findAll()).extracting("quantitePhysiqueApres").containsExactly(5, 3, 0);
    }

    @Test
    void secondeSaisie_quandLeStockNeSuffitPlus_estRefusee() {
        pendantLaProchaineLecture(rebut(4));

        assertThatThrownBy(() -> service.enregistrer(rebut(3), "magasinier-1"))
                .isInstanceOfSatisfying(MetierException.class,
                        refus -> assertThat(refus.getCode()).isEqualTo("STOCK_INSUFFISANT"));
        assertThat(mouvements.findAll()).extracting("quantitePhysiqueApres").containsExactly(5, 1);
    }

    /** Un autre utilisateur enregistre son mouvement juste après la prochaine lecture de la pièce. */
    private void pendantLaProchaineLecture(MouvementRequete autreSaisie) {
        AtomicBoolean premiereLecture = new AtomicBoolean(true);
        doAnswer(appel -> {
            Optional<Piece> piece = Optional.ofNullable(entites.find(Piece.class, pieceId));
            if (premiereLecture.getAndSet(false)) {
                CompletableFuture.runAsync(() -> service.enregistrer(autreSaisie, "magasinier-2")).join();
            }
            return piece;
        }).when(pieces).findById(pieceId);
    }

    private MouvementRequete rebut(int quantite) {
        return new MouvementRequete(TypeMouvement.MISE_AU_REBUT, pieceId, quantite, null, null, "Pièce abîmée");
    }
}
