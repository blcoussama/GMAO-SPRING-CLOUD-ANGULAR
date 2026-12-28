package ma.gmao.stock.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import ma.gmao.stock.dto.PieceCreationRequete;
import ma.gmao.stock.dto.PieceDto;
import ma.gmao.stock.dto.PieceModificationRequete;
import ma.gmao.stock.entity.ClasseAbc;
import ma.gmao.stock.entity.EtatDormance;
import ma.gmao.stock.entity.Piece;
import ma.gmao.stock.exception.MetierException;
import ma.gmao.stock.repository.DatesPiece;
import ma.gmao.stock.repository.MouvementRepository;
import ma.gmao.stock.repository.PieceRepository;
import ma.gmao.stock.repository.ReservationRepository;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class PieceServiceTest {

    @Mock
    private PieceRepository pieces;
    @Mock
    private MouvementRepository mouvements;
    @Mock
    private ReservationRepository reservations;
    @InjectMocks
    private PieceService service;

    private final Piece roulement = new Piece("ROUL-6205", "Roulement à billes 6205", "pièce",
            new BigDecimal("45.00"), 1L, 5, 2, 4, "A-03-2");

    @BeforeEach
    void preparer() {
        ReflectionTestUtils.setField(roulement, "id", 1L);
        lenient().when(pieces.findById(1L)).thenReturn(Optional.of(roulement));
        lenient().when(pieces.saveAndFlush(any())).thenAnswer(appel -> appel.getArgument(0));
    }

    @Test
    void creation_donneLesValeursInitiales() {
        PieceDto creee = service.creer(creation("COUR-01", 2, 4));

        assertThat(creee.criticite()).isEqualTo(3);
        assertThat(creee.classeAbc()).isEqualTo(ClasseAbc.C);
        assertThat(creee.etatDormance()).isEqualTo(EtatDormance.ACTIVE);
        assertThat(creee.seuilsVerrouilles()).isFalse();
        assertThat(creee.quantitePhysique()).isZero();
        assertThat(creee.quantiteDisponible()).isZero();
        assertThat(creee.sousSeuilMin()).isTrue();
        assertThat(creee.valeurStock()).isZero();
        assertThat(creee.datePremiereEntree()).isNull();
        assertThat(creee.emplacements()).singleElement()
                .satisfies(emplacement -> assertThat(emplacement.emplacement()).isEqualTo("B-01-1"));
    }

    @Test
    void creation_quandSeuilMinSuperieurAuMax_estRefusee() {
        assertThatThrownBy(() -> service.creer(creation("COUR-01", 5, 4)))
                .isInstanceOfSatisfying(MetierException.class, refus -> {
                    assertThat(refus.getCode()).isEqualTo("VALIDATION_ECHOUEE");
                    assertThat(refus.getDetails()).containsOnlyKeys("stockMax");
                });
        verify(pieces, never()).saveAndFlush(any());
    }

    @Test
    void creation_quandReferenceDejaUtilisee_estRefusee() {
        when(pieces.existsByReference("ROUL-6205")).thenReturn(true);

        assertRefus(() -> service.creer(creation("ROUL-6205", 2, 4)), "REFERENCE_DEJA_UTILISEE");
    }

    @Test
    void creation_quandReferencePriseAuMemeMoment_estRefusee() {
        when(pieces.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("... UK_PIECE_REFERENCE ..."));

        assertRefus(() -> service.creer(creation("COUR-01", 2, 4)), "REFERENCE_DEJA_UTILISEE");
    }

    @Test
    void modification_neChangeNiLesSeuilsNiLesQuantites() {
        roulement.getStock().appliquer(7);

        PieceDto modifiee = service.modifier(1L, modification("ROUL-6205-2RS"));

        assertThat(modifiee.reference()).isEqualTo("ROUL-6205-2RS");
        assertThat(modifiee.prixUnitaire()).isEqualByComparingTo("50.00");
        assertThat(modifiee.delaiAppro()).isEqualTo(10);
        assertThat(List.of(modifiee.stockMin(), modifiee.stockMax(), modifiee.quantitePhysique()))
                .containsExactly(2, 4, 7);
    }

    @Test
    void modification_quandReferenceDUneAutrePiece_estRefusee() {
        when(pieces.existsByReferenceAndIdNot("COUR-01", 1L)).thenReturn(true);

        assertRefus(() -> service.modifier(1L, modification("COUR-01")), "REFERENCE_DEJA_UTILISEE");
    }

    @Test
    void pieceInconnue_estRefusee() {
        assertRefus(() -> service.lire(99L), "PIECE_INTROUVABLE");
        assertRefus(() -> service.modifier(99L, modification("X")), "PIECE_INTROUVABLE");
    }

    @Test
    void fiche_calculeLaValeurEtLitLesDatesDesMouvements() {
        roulement.getStock().appliquer(3);
        Instant entree = Instant.parse("2025-10-01T08:00:00Z");
        Instant sortie = Instant.parse("2025-11-01T08:00:00Z");
        when(mouvements.datesDesPieces(List.of(1L))).thenReturn(List.of(new DatesPiece(1L, entree, sortie)));

        PieceDto fiche = service.lire(1L);

        assertThat(fiche.valeurStock()).isEqualByComparingTo("135.00");
        assertThat(fiche.sousSeuilMin()).isFalse();
        assertThat(fiche.datePremiereEntree()).isEqualTo(entree);
        assertThat(fiche.dateDerniereSortieOt()).isEqualTo(sortie);
    }

    private static PieceCreationRequete creation(String reference, int stockMin, int stockMax) {
        return new PieceCreationRequete(reference, "Courroie", "pièce", new BigDecimal("80.00"), 1L, 7,
                stockMin, stockMax, "B-01-1");
    }

    private static PieceModificationRequete modification(String reference) {
        return new PieceModificationRequete(reference, "Roulement étanche", "pièce", new BigDecimal("50.00"), 2L, 10);
    }

    private static void assertRefus(ThrowingCallable action, String code) {
        assertThatThrownBy(action).isInstanceOfSatisfying(MetierException.class,
                refus -> assertThat(refus.getCode()).isEqualTo(code));
    }
}
