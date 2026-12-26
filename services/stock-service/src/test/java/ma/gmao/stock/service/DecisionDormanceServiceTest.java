package ma.gmao.stock.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import ma.gmao.stock.dto.DecisionDormanceDto;
import ma.gmao.stock.dto.DecisionDormanceRequete;
import ma.gmao.stock.entity.EtatDormance;
import ma.gmao.stock.entity.Mouvement;
import ma.gmao.stock.entity.Piece;
import ma.gmao.stock.entity.TypeDecision;
import ma.gmao.stock.entity.TypeMouvement;
import ma.gmao.stock.exception.MetierException;
import ma.gmao.stock.repository.DecisionDormanceRepository;
import ma.gmao.stock.repository.PieceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class DecisionDormanceServiceTest {

    private static final String MAGASINIER = "utilisateur-magasinier";

    @Mock
    private PieceRepository pieces;
    @Mock
    private DecisionDormanceRepository decisions;
    @Mock
    private MouvementService mouvements;
    @InjectMocks
    private DecisionDormanceService service;

    private final Piece accouplement = new Piece("ACC-01", "Accouplement de moteur", "pièce",
            new BigDecimal("2500.00"), 1L, 20, 1, 3, "C-02-1");

    @BeforeEach
    void preparer() {
        ReflectionTestUtils.setField(accouplement, "id", 1L);
        etat(EtatDormance.DORMANTE);
        accouplement.getStock().appliquer(3);
        lenient().when(pieces.findById(1L)).thenReturn(Optional.of(accouplement));
        lenient().when(decisions.save(any())).thenAnswer(appel -> appel.getArgument(0));
    }

    @Test
    void conserver_enregistreSeulementLaDecision() {
        Instant avant = Instant.now();

        DecisionDormanceDto decision = decider(TypeDecision.CONSERVER, null);

        assertThat(decision.pieceId()).isEqualTo(1L);
        assertThat(decision.motif()).isEqualTo("Motif de test");
        assertThat(decision.auteurId()).isEqualTo(MAGASINIER);
        assertThat(decision.date()).isBetween(avant, Instant.now());
        assertThat(decision.mouvementId()).isNull();
        assertThat(accouplement.getStockMax()).isEqualTo(3);
        assertThat(accouplement.isSeuilsVerrouilles()).isFalse();
        verifyNoInteractions(mouvements);
    }

    @Test
    void nePlusRacheter_metLesSeuilsAZeroEtLesVerrouille() {
        decider(TypeDecision.NE_PLUS_RACHETER, null);

        assertThat(accouplement.getStockMin()).isZero();
        assertThat(accouplement.getStockMax()).isZero();
        assertThat(accouplement.isSeuilsVerrouilles()).isTrue();
        verifyNoInteractions(mouvements);
    }

    @ParameterizedTest
    @EnumSource(names = {"RETOUR_FOURNISSEUR", "MISE_AU_REBUT"})
    void reduction_creeLeMouvementDuMemeType(TypeDecision type) {
        TypeMouvement typeMouvement = TypeMouvement.valueOf(type.name());
        Mouvement mouvement = new Mouvement(accouplement, typeMouvement, -2, null, "Motif de test", MAGASINIER,
                Instant.now());
        ReflectionTestUtils.setField(mouvement, "id", 12L);
        when(mouvements.retirer(accouplement, typeMouvement, 2, "Motif de test", MAGASINIER)).thenReturn(mouvement);

        assertThat(decider(type, 2).mouvementId()).isEqualTo(12L);
    }

    @ParameterizedTest
    @EnumSource(names = {"RETOUR_FOURNISSEUR", "MISE_AU_REBUT"})
    void reduction_sansQuantite_estRefusee(TypeDecision type) {
        assertRefus(type, "QUANTITE_OBLIGATOIRE");
    }

    @ParameterizedTest
    @EnumSource(value = EtatDormance.class, mode = EnumSource.Mode.EXCLUDE, names = "DORMANTE")
    void decision_surUnePieceNonDormante_estRefusee(EtatDormance etat) {
        etat(etat);

        assertRefus(TypeDecision.CONSERVER, "PIECE_NON_DORMANTE");
    }

    @Test
    void pieceInconnue_estRefusee() {
        when(pieces.findById(1L)).thenReturn(Optional.empty());

        assertRefus(TypeDecision.CONSERVER, "PIECE_INTROUVABLE");
    }

    private DecisionDormanceDto decider(TypeDecision type, Integer quantite) {
        return service.decider(1L, new DecisionDormanceRequete(type, "Motif de test", quantite), MAGASINIER);
    }

    private void assertRefus(TypeDecision type, String code) {
        assertThatThrownBy(() -> decider(type, null)).isInstanceOfSatisfying(MetierException.class,
                refus -> assertThat(refus.getCode()).isEqualTo(code));
        verify(decisions, never()).save(any());
    }

    /** L'état est fixé par le calcul mensuel : aucune méthode de l'entité ne le change. */
    private void etat(EtatDormance etat) {
        ReflectionTestUtils.setField(accouplement, "etatDormance", etat);
    }
}
