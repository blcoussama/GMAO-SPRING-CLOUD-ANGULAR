package ma.gmao.equipement.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;

import ma.gmao.equipement.dto.EquipementDto;
import ma.gmao.equipement.dto.EquipementRequete;
import ma.gmao.equipement.entity.ActionEquipement;
import ma.gmao.equipement.entity.Atelier;
import ma.gmao.equipement.entity.Equipement;
import ma.gmao.equipement.entity.HistoriqueEquipement;
import ma.gmao.equipement.entity.StatutEquipement;
import ma.gmao.equipement.exception.MetierException;
import ma.gmao.equipement.repository.AtelierRepository;
import ma.gmao.equipement.repository.EquipementRepository;
import ma.gmao.equipement.repository.HistoriqueEquipementRepository;
import ma.gmao.equipement.repository.OtOuvertRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

@ExtendWith(MockitoExtension.class)
class EquipementServiceTest {

    private static final String UTILISATEUR = "utilisateur-responsable";

    @Mock
    private EquipementRepository equipements;
    @Mock
    private AtelierRepository ateliers;
    @Mock
    private HistoriqueEquipementRepository historique;
    @Mock
    private OtOuvertRepository ots;
    @InjectMocks
    private EquipementService service;

    private final Atelier atelier = new Atelier("Atelier de pompage", "Site Nord");

    @BeforeEach
    void preparer() {
        lenient().when(ateliers.findById(1L)).thenReturn(Optional.of(atelier));
        lenient().when(equipements.saveAndFlush(any())).thenAnswer(appel -> appel.getArgument(0));
    }

    @Test
    void creation_metEnServiceEtTraceQuiEtQuand() {
        Instant avant = Instant.now();

        EquipementDto cree = service.creer(requete("P-102", 1L, 1), UTILISATEUR);

        assertThat(cree.statut()).isEqualTo(StatutEquipement.EN_SERVICE);
        assertThat(cree.criticite()).isEqualTo(1);
        assertThat(cree.atelierNom()).isEqualTo("Atelier de pompage");
        HistoriqueEquipement trace = traceEnregistree();
        assertThat(trace.getAction()).isEqualTo(ActionEquipement.CREATION);
        assertThat(trace.getUtilisateurId()).isEqualTo(UTILISATEUR);
        assertThat(trace.getDateAction()).isBetween(avant, Instant.now());
    }

    @Test
    void creation_quandCodeDejaUtilise_estRefusee() {
        when(equipements.existsByCode("P-102")).thenReturn(true);

        assertRefus(() -> service.creer(requete("P-102", 1L, 1), UTILISATEUR), "CODE_EQUIPEMENT_DEJA_UTILISE");
    }

    @Test
    void creation_quandAtelierInconnu_estRefusee() {
        assertRefus(() -> service.creer(requete("P-102", 99L, 1), UTILISATEUR), "ATELIER_INTROUVABLE");
    }

    @Test
    void creation_quandMemeCodeEnregistreEnMemeTemps_estRefusee() {
        when(equipements.saveAndFlush(any()))
                .thenThrow(new DataIntegrityViolationException("violation de uk_equipement_code"));

        assertRefus(() -> service.creer(requete("P-102", 1L, 1), UTILISATEUR), "CODE_EQUIPEMENT_DEJA_UTILISE");
    }

    @Test
    void modification_changeLaCriticiteSansChangerLeStatut() {
        Equipement archive = equipementExistant();
        archive.archiver();

        EquipementDto modifie = service.modifier(5L, requete("P-102", 1L, 3), UTILISATEUR);

        assertThat(modifie.criticite()).isEqualTo(3);
        assertThat(modifie.statut()).isEqualTo(StatutEquipement.ARCHIVE);
        assertThat(traceEnregistree().getAction()).isEqualTo(ActionEquipement.MODIFICATION);
    }

    @Test
    void modification_quandCodeDUnAutreEquipement_estRefusee() {
        equipementExistant();
        when(equipements.existsByCodeAndIdNot("C-201", 5L)).thenReturn(true);

        assertRefus(() -> service.modifier(5L, requete("C-201", 1L, 1), UTILISATEUR), "CODE_EQUIPEMENT_DEJA_UTILISE");
    }

    @Test
    void archivage_passeLeStatutAArchive() {
        equipementExistant();

        EquipementDto archive = service.archiver(5L, UTILISATEUR);

        assertThat(archive.statut()).isEqualTo(StatutEquipement.ARCHIVE);
        assertThat(traceEnregistree().getAction()).isEqualTo(ActionEquipement.ARCHIVAGE);
    }

    @Test
    void archivage_quandDejaArchive_estRefuse() {
        equipementExistant().archiver();

        assertRefus(() -> service.archiver(5L, UTILISATEUR), "EQUIPEMENT_ARCHIVE");
    }

    @Test
    void lecture_quandEquipementInconnu_estRefusee() {
        assertRefus(() -> service.lire(404L), "EQUIPEMENT_INTROUVABLE");
    }

    private Equipement equipementExistant() {
        Equipement equipement = new Equipement("P-102", "Pompe principale ligne 1", atelier, null, null, 1);
        when(equipements.findById(5L)).thenReturn(Optional.of(equipement));
        return equipement;
    }

    private static EquipementRequete requete(String code, Long atelierId, int criticite) {
        return new EquipementRequete(code, "Pompe principale ligne 1", atelierId, "Fabricant A",
                LocalDate.of(2020, 3, 1), criticite);
    }

    private HistoriqueEquipement traceEnregistree() {
        ArgumentCaptor<HistoriqueEquipement> trace = ArgumentCaptor.forClass(HistoriqueEquipement.class);
        verify(historique).save(trace.capture());
        return trace.getValue();
    }

    /** Une demande refusée renvoie le code attendu et ne laisse aucune trace. */
    private void assertRefus(org.assertj.core.api.ThrowableAssert.ThrowingCallable demande, String code) {
        assertThatThrownBy(demande)
                .isInstanceOfSatisfying(MetierException.class, e -> assertThat(e.getCode()).isEqualTo(code));
        verify(historique, never()).save(any());
    }
}
