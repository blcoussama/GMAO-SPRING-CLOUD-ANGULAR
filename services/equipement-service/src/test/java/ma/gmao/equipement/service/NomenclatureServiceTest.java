package ma.gmao.equipement.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import ma.gmao.equipement.dto.CriticitePieceDto;
import ma.gmao.equipement.dto.LigneNomenclatureDto;
import ma.gmao.equipement.dto.LigneNomenclatureRequete;
import ma.gmao.equipement.entity.ActionEquipement;
import ma.gmao.equipement.entity.Atelier;
import ma.gmao.equipement.entity.Equipement;
import ma.gmao.equipement.entity.HistoriqueEquipement;
import ma.gmao.equipement.entity.LigneNomenclature;
import ma.gmao.equipement.entity.StatutEquipement;
import ma.gmao.equipement.exception.MetierException;
import ma.gmao.equipement.repository.EquipementRepository;
import ma.gmao.equipement.repository.HistoriqueEquipementRepository;
import ma.gmao.equipement.repository.LigneNomenclatureRepository;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

@ExtendWith(MockitoExtension.class)
class NomenclatureServiceTest {

    private static final String UTILISATEUR = "utilisateur-responsable";
    private static final Long POMPE = 5L;
    private static final Long ROULEMENT = 40L;

    @Mock
    private LigneNomenclatureRepository lignes;
    @Mock
    private EquipementRepository equipements;
    @Mock
    private HistoriqueEquipementRepository historique;
    @InjectMocks
    private NomenclatureService service;

    private final Equipement pompe = new Equipement("P-102", "Pompe principale ligne 1",
            new Atelier("Atelier de pompage", "Site Nord"), null, null, 1);

    @BeforeEach
    void preparer() {
        lenient().when(equipements.findById(POMPE)).thenReturn(Optional.of(pompe));
        lenient().when(lignes.saveAndFlush(any())).thenAnswer(appel -> appel.getArgument(0));
    }

    @Test
    void ajout_enregistreLaPieceEtTraceQuiEtQuand() {
        Instant avant = Instant.now();

        LigneNomenclatureDto ligne = service.ajouter(POMPE, new LigneNomenclatureRequete(ROULEMENT, 2), UTILISATEUR);

        assertThat(ligne.pieceId()).isEqualTo(ROULEMENT);
        assertThat(ligne.quantiteMontee()).isEqualTo(2);
        assertTrace(ActionEquipement.AJOUT_PIECE, avant);
    }

    @Test
    void ajout_surUnEquipementArchive_estPermis() {
        pompe.archiver();

        service.ajouter(POMPE, new LigneNomenclatureRequete(ROULEMENT, 2), UTILISATEUR);

        verify(lignes).saveAndFlush(any());
    }

    @Test
    void ajout_quandPieceDejaPresente_estRefuse() {
        when(lignes.existsByEquipementIdAndPieceId(POMPE, ROULEMENT)).thenReturn(true);

        assertRefus(() -> service.ajouter(POMPE, new LigneNomenclatureRequete(ROULEMENT, 2), UTILISATEUR),
                "PIECE_DEJA_DANS_NOMENCLATURE");
    }

    @Test
    void ajout_quandMemePieceAjouteeEnMemeTemps_estRefuse() {
        when(lignes.saveAndFlush(any()))
                .thenThrow(new DataIntegrityViolationException("violation de uk_ligne_nomenclature_piece"));

        assertRefus(() -> service.ajouter(POMPE, new LigneNomenclatureRequete(ROULEMENT, 2), UTILISATEUR),
                "PIECE_DEJA_DANS_NOMENCLATURE");
    }

    @Test
    void retrait_supprimeLaLigneEtTraceQuiEtQuand() {
        Instant avant = Instant.now();
        ligneExistante();
        when(lignes.supprimer(9L)).thenReturn(1);

        service.retirer(POMPE, 9L, UTILISATEUR);

        assertTrace(ActionEquipement.RETRAIT_PIECE, avant);
    }

    @Test
    void retrait_quandLigneInconnue_estRefuse() {
        assertRefus(() -> service.retirer(POMPE, 404L, UTILISATEUR), "LIGNE_NOMENCLATURE_INTROUVABLE");
        verify(lignes, never()).supprimer(any());
    }

    @Test
    void retrait_quandLigneRetireeEnMemeTemps_estRefuse() {
        ligneExistante();
        when(lignes.supprimer(9L)).thenReturn(0);

        assertRefus(() -> service.retirer(POMPE, 9L, UTILISATEUR), "LIGNE_NOMENCLATURE_INTROUVABLE");
    }

    @Test
    void criticiteDUnePiece_estLaPlusGraveDeSesEquipements() {
        Equipement climatisation = new Equipement("CL-01", "Climatisation des bureaux", pompe.getAtelier(),
                null, null, 3);
        when(lignes.findByEquipementStatutNotOrderByPieceIdAscEquipementIdAsc(StatutEquipement.ARCHIVE))
                .thenReturn(List.of(
                        new LigneNomenclature(climatisation, ROULEMENT, 1),
                        new LigneNomenclature(pompe, ROULEMENT, 2),
                        new LigneNomenclature(climatisation, 41L, 1)));

        assertThat(service.criticitesPieces())
                .extracting(CriticitePieceDto::pieceId, CriticitePieceDto::criticite)
                .containsExactly(tuple(ROULEMENT, 1), tuple(41L, 3));
    }

    private void ligneExistante() {
        when(lignes.findByIdAndEquipementId(9L, POMPE))
                .thenReturn(Optional.of(new LigneNomenclature(pompe, ROULEMENT, 2)));
    }

    private void assertTrace(ActionEquipement action, Instant avant) {
        ArgumentCaptor<HistoriqueEquipement> capture = ArgumentCaptor.forClass(HistoriqueEquipement.class);
        verify(historique).save(capture.capture());
        HistoriqueEquipement trace = capture.getValue();
        assertThat(trace.getAction()).isEqualTo(action);
        assertThat(trace.getEquipement()).isSameAs(pompe);
        assertThat(trace.getPieceId()).isEqualTo(ROULEMENT);
        assertThat(trace.getQuantiteMontee()).isEqualTo(2);
        assertThat(trace.getUtilisateurId()).isEqualTo(UTILISATEUR);
        assertThat(trace.getDateAction()).isBetween(avant, Instant.now());
    }

    /** Une demande refusée renvoie le code attendu et ne laisse aucune trace. */
    private void assertRefus(ThrowingCallable demande, String code) {
        assertThatThrownBy(demande)
                .isInstanceOfSatisfying(MetierException.class, e -> assertThat(e.getCode()).isEqualTo(code));
        verify(historique, never()).save(any());
    }
}
