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
import java.util.Optional;

import ma.gmao.stock.dto.MouvementDto;
import ma.gmao.stock.dto.MouvementRequete;
import ma.gmao.stock.entity.Piece;
import ma.gmao.stock.entity.TypeMouvement;
import ma.gmao.stock.exception.MetierException;
import ma.gmao.stock.messaging.EvenementsStock;
import ma.gmao.stock.repository.MouvementRepository;
import ma.gmao.stock.repository.PieceRepository;
import ma.gmao.stock.repository.ReservationRepository;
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
class MouvementServiceTest {

    private static final String MAGASINIER = "utilisateur-magasinier";
    private static final Long OT = 7L;

    @Mock
    private PieceRepository pieces;
    @Mock
    private MouvementRepository mouvements;
    @Mock
    private ReservationRepository reservations;
    @Mock
    private AttenteService attente;
    @Mock
    private AlerteService alertes;
    @Mock
    private EvenementsStock evenements;
    @InjectMocks
    private MouvementService service;

    /** 5 en stock, dont 2 réservées : 3 disponibles. */
    private final Piece roulement = new Piece("ROUL-6205", "Roulement à billes 6205", "pièce",
            new BigDecimal("45.00"), 1L, 5, 2, 4, "A-03-2");

    @BeforeEach
    void preparer() {
        ReflectionTestUtils.setField(roulement, "id", 1L);
        roulement.getStock().appliquer(5);
        ReflectionTestUtils.setField(roulement.getStock(), "quantiteReservee", 2);
        lenient().when(pieces.findById(1L)).thenReturn(Optional.of(roulement));
        lenient().when(mouvements.save(any())).thenAnswer(appel -> appel.getArgument(0));
    }

    @ParameterizedTest
    @EnumSource(names = {"RETOUR_FOURNISSEUR", "MISE_AU_REBUT"})
    void retrait_dansLaLimiteDuDisponible_diminueLeStockEtTraceQuiEtQuand(TypeMouvement type) {
        Instant avant = Instant.now();

        MouvementDto mouvement = service.enregistrer(quantite(type, 3), MAGASINIER);

        assertThat(mouvement.variation()).isEqualTo(-3);
        assertThat(mouvement.quantite()).isEqualTo(3);
        assertThat(mouvement.quantitePhysiqueApres()).isEqualTo(2);
        assertThat(mouvement.motif()).isEqualTo("Motif de test");
        assertThat(mouvement.utilisateurId()).isEqualTo(MAGASINIER);
        assertThat(mouvement.date()).isBetween(avant, Instant.now());
        assertThat(roulement.getStock().getQuantitePhysique()).isEqualTo(2);
    }

    @ParameterizedTest
    @EnumSource(names = {"RETOUR_FOURNISSEUR", "MISE_AU_REBUT"})
    void retrait_quandSuperieurAuDisponible_estRefuse(TypeMouvement type) {
        // 4 tiennent dans le stock physique, mais 2 des 5 sont réservées
        assertRefus(quantite(type, 4), "STOCK_INSUFFISANT", null);
    }

    @Test
    void retour_dansLaLimiteDesSorties_augmenteLeStock() {
        when(mouvements.quantiteARendre(1L, OT)).thenReturn(2L);

        MouvementDto mouvement = service.enregistrer(retour(2, OT), MAGASINIER);

        assertThat(mouvement.variation()).isEqualTo(2);
        assertThat(mouvement.otId()).isEqualTo(OT);
        assertThat(mouvement.quantitePhysiqueApres()).isEqualTo(7);
    }

    @Test
    void retour_quandSuperieurAuxSorties_estRefuse() {
        when(mouvements.quantiteARendre(1L, OT)).thenReturn(2L);

        assertRefus(retour(3, OT), "RETOUR_SUPERIEUR_AUX_SORTIES", null);
    }

    @Test
    void correction_enPlusOuEnMoins_enregistreLEcart() {
        MouvementDto hausse = service.enregistrer(correction(8), MAGASINIER);
        MouvementDto baisse = service.enregistrer(correction(6), MAGASINIER);

        assertThat(hausse.variation()).isEqualTo(3);
        assertThat(baisse.variation()).isEqualTo(-2);
        assertThat(baisse.quantite()).isEqualTo(2);
        assertThat(baisse.quantitePhysiqueApres()).isEqualTo(6);
    }

    @Test
    void correction_sansEcart_estRefusee() {
        assertRefus(correction(5), "VALIDATION_ECHOUEE", "quantitePhysiqueComptee");
    }

    @Test
    void champExigeParLeType_quandAbsent_estRefuse() {
        assertRefus(correction(null), "VALIDATION_ECHOUEE", "quantitePhysiqueComptee");
        assertRefus(retour(null, OT), "VALIDATION_ECHOUEE", "quantite");
        assertRefus(retour(1, null), "VALIDATION_ECHOUEE", "otId");
        assertRefus(quantite(TypeMouvement.MISE_AU_REBUT, null), "VALIDATION_ECHOUEE", "quantite");
    }

    @ParameterizedTest
    @EnumSource(names = {"ENTREE", "SORTIE_OT"})
    void typeReserveAuxReceptionsEtAuxReservations_estRefuse(TypeMouvement type) {
        assertRefus(quantite(type, 1), "TYPE_MOUVEMENT_INTERDIT", null);
    }

    @Test
    void pieceInconnue_estRefusee() {
        assertRefus(new MouvementRequete(TypeMouvement.MISE_AU_REBUT, 99L, 1, null, null, "Motif"),
                "PIECE_INTROUVABLE", null);
    }

    /** Le refus porte le bon code (et le champ en cause), et rien n'a changé. */
    private void assertRefus(MouvementRequete requete, String code, String champ) {
        assertThatThrownBy(() -> service.enregistrer(requete, MAGASINIER))
                .isInstanceOfSatisfying(MetierException.class, refus -> {
                    assertThat(refus.getCode()).isEqualTo(code);
                    if (champ != null) {
                        assertThat(refus.getDetails()).containsOnlyKeys(champ);
                    }
                });
        assertThat(roulement.getStock().getQuantitePhysique()).isEqualTo(5);
        verify(mouvements, never()).save(any());
    }

    private static MouvementRequete quantite(TypeMouvement type, Integer quantite) {
        return new MouvementRequete(type, 1L, quantite, null, null, "Motif de test");
    }

    private static MouvementRequete retour(Integer quantite, Long otId) {
        return new MouvementRequete(TypeMouvement.RETOUR, 1L, quantite, null, otId, "Pièce non utilisée");
    }

    private static MouvementRequete correction(Integer comptee) {
        return new MouvementRequete(TypeMouvement.CORRECTION_INVENTAIRE, 1L, null, comptee, null, "Comptage");
    }
}
