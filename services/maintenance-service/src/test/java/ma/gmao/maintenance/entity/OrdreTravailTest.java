package ma.gmao.maintenance.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import ma.gmao.maintenance.exception.MetierException;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Règles de passage d'un statut à l'autre. */
class OrdreTravailTest {

    private static final Instant DEBUT = Instant.parse("2026-01-12T08:00:00Z");
    private static final String RESPONSABLE = "samira";
    private static final String TECHNICIEN = "ahmed";

    private final OrdreTravail ot = new OrdreTravail(
            new Panne(5L, "Fuite", Gravite.MOYENNE, true, DEBUT, "omar"), 1);

    private int minutes;

    @Test
    void parcoursComplet_enregistreChaqueStatutAvecSonAuteurEtSesDates() {
        jusquA(StatutOT.TERMINE);
        ot.cloturer(RESPONSABLE, null, plusTard());

        assertThat(ot.getHistorique()).extracting(HistoriqueStatut::getStatut).containsExactly(StatutOT.CREE,
                StatutOT.PLANIFIE, StatutOT.EN_DIAGNOSTIC, StatutOT.EN_REPARATION, StatutOT.TERMINE, StatutOT.CLOTURE);
        assertThat(ot.getHistorique()).extracting(HistoriqueStatut::getUtilisateurId)
                .containsExactly("omar", RESPONSABLE, TECHNICIEN, TECHNICIEN, TECHNICIEN, RESPONSABLE);
        // La fin d'un statut est le début du suivant ; le dernier reste ouvert
        for (int i = 1; i < ot.getHistorique().size(); i++) {
            assertThat(ot.getHistorique().get(i - 1).getDateFin()).isEqualTo(ot.getHistorique().get(i).getDateDebut());
        }
        assertThat(ot.getHistorique().getLast().getDateFin()).isNull();
        assertThat(ot.getDateCloture()).isNotNull();
        assertThat(ot.getCompteRendu().getStatut()).isEqualTo(StatutCompteRendu.VALIDE);
    }

    @ParameterizedTest
    @EnumSource(names = {"CREE", "PLANIFIE", "EN_ATTENTE_PIECE", "CLOTURE", "ANNULE"})
    void statutNonChoisiALaMain_estRefuse(StatutOT cible) {
        jusquA(StatutOT.EN_DIAGNOSTIC);
        assertRefus(() -> ot.avancer(cible, null, TECHNICIEN, plusTard()), "TRANSITION_INTERDITE");
    }

    @Test
    void etapeSautee_estRefusee() {
        assertRefus(() -> ot.avancer(StatutOT.EN_DIAGNOSTIC, null, TECHNICIEN, plusTard()), "TRANSITION_INTERDITE");
        jusquA(StatutOT.PLANIFIE);
        assertRefus(() -> ot.avancer(StatutOT.EN_REPARATION, null, TECHNICIEN, plusTard()), "TRANSITION_INTERDITE");
    }

    @Test
    void reservationPartielle_passeOtEnAttenteSansUtilisateur_puisBloqueLaReparation() {
        jusquA(StatutOT.EN_DIAGNOSTIC);
        UUID demande = demander();

        ot.enregistrerReservation(demande, false, plusTard());

        assertThat(ot.getStatut()).isEqualTo(StatutOT.EN_ATTENTE_PIECE);
        assertThat(ot.getHistorique().getLast().getUtilisateurId()).isNull();
        assertRefus(() -> ot.avancer(StatutOT.EN_REPARATION, null, TECHNICIEN, plusTard()), "PIECES_MANQUANTES");

        ot.enregistrerReservation(demande, true, plusTard());
        // Le statut ne change pas tout seul : le technicien commence quand il a récupéré les pièces
        assertThat(ot.getStatut()).isEqualTo(StatutOT.EN_ATTENTE_PIECE);
        ot.avancer(StatutOT.EN_REPARATION, null, TECHNICIEN, plusTard());
        assertThat(ot.getStatut()).isEqualTo(StatutOT.EN_REPARATION);
    }

    @Test
    void demandeEnAttenteDEnvoi_bloqueLaReparationSansChangerLeStatut() {
        jusquA(StatutOT.EN_DIAGNOSTIC);
        demander();

        assertThat(ot.getStatut()).isEqualTo(StatutOT.EN_DIAGNOSTIC);
        assertThat(ot.isPiecesManquantes()).isTrue();
        assertRefus(() -> ot.avancer(StatutOT.EN_REPARATION, null, TECHNICIEN, plusTard()), "PIECES_MANQUANTES");
    }

    @Test
    void demandePendantLaReparation_quandUnePieceManque_remetEnAttente() {
        jusquA(StatutOT.EN_REPARATION);
        ot.enregistrerReservation(demander(), false, plusTard());
        assertThat(ot.getStatut()).isEqualTo(StatutOT.EN_ATTENTE_PIECE);
    }

    @Test
    void demandeAvantLeDiagnostic_estRefusee() {
        jusquA(StatutOT.PLANIFIE);
        assertRefus(this::demander, "STATUT_OT_INCOMPATIBLE");
    }

    @Test
    void terminer_sansCompteRendu_estRefuse() {
        jusquA(StatutOT.EN_REPARATION);
        assertRefus(() -> ot.avancer(StatutOT.TERMINE, null, TECHNICIEN, plusTard()), "COMPTE_RENDU_ABSENT");
    }

    @Test
    void compteRenduRenvoye_laisseLOtTermineEtSeCorrige() {
        jusquA(StatutOT.TERMINE);
        assertRefus(() -> ot.saisirCompteRendu("Autre", "Autre", TECHNICIEN, plusTard()), "STATUT_OT_INCOMPATIBLE");

        ot.renvoyerCompteRendu("Préciser la cause");
        assertThat(ot.getStatut()).isEqualTo(StatutOT.TERMINE);
        assertThat(ot.getCompteRendu().getCommentaireRenvoi()).isEqualTo("Préciser la cause");
        assertRefus(() -> ot.cloturer(RESPONSABLE, null, plusTard()), "STATUT_OT_INCOMPATIBLE");

        ot.saisirCompteRendu("Joint usé", "Joint remplacé", TECHNICIEN, plusTard());
        assertThat(ot.getCompteRendu().getStatut()).isEqualTo(StatutCompteRendu.A_VALIDER);
        ot.cloturer(RESPONSABLE, null, plusTard());
        assertRefus(() -> ot.saisirCompteRendu("Autre", "Autre", TECHNICIEN, plusTard()), "COMPTE_RENDU_VALIDE");
    }

    @Test
    void annulation_estPossibleAvantTermineSeulement() {
        jusquA(StatutOT.TERMINE);
        assertRefus(() -> ot.annuler("Doublon", RESPONSABLE, plusTard()), "STATUT_OT_INCOMPATIBLE");
    }

    @Test
    void reaffectation_gardeLeStatutEtRemplaceLesTechniciens() {
        jusquA(StatutOT.EN_DIAGNOSTIC);
        ot.planifier(Set.of("karim"), null, RESPONSABLE, plusTard());
        assertThat(ot.getStatut()).isEqualTo(StatutOT.EN_DIAGNOSTIC);
        assertThat(ot.getPriorite()).isEqualTo(1);
        assertThat(ot.estAffecteA("karim")).isTrue();
        assertThat(ot.estAffecteA(TECHNICIEN)).isFalse();
    }

    @Test
    void preventif_commencePlanifie_etPrepareSesPiecesDesCeStatut() {
        OrdreTravail preventif = preventif();
        assertThat(preventif.getStatut()).isEqualTo(StatutOT.PLANIFIE);
        assertThat(preventif.getHistorique()).singleElement()
                .extracting(HistoriqueStatut::getUtilisateurId).isEqualTo(RESPONSABLE);

        UUID demande = UUID.randomUUID();
        preventif.demanderPieces(demande, Map.of(40L, 1), plusTard());
        preventif.enregistrerReservation(demande, true, plusTard());
        preventif.avancer(StatutOT.EN_DIAGNOSTIC, null, TECHNICIEN, plusTard());
        preventif.avancer(StatutOT.EN_REPARATION, null, TECHNICIEN, plusTard());
        assertThat(preventif.getStatut()).isEqualTo(StatutOT.EN_REPARATION);
    }

    @Test
    void preventif_quandUnePieceManque_passeEnAttente_puisSeRepareQuandElleArrive() {
        OrdreTravail preventif = preventif();
        UUID demande = UUID.randomUUID();
        preventif.demanderPieces(demande, Map.of(40L, 1), plusTard());
        preventif.enregistrerReservation(demande, false, plusTard());
        assertThat(preventif.getStatut()).isEqualTo(StatutOT.EN_ATTENTE_PIECE);

        preventif.actualiserReservations(true, plusTard());
        preventif.avancer(StatutOT.EN_REPARATION, null, TECHNICIEN, plusTard());
        assertThat(preventif.getStatut()).isEqualTo(StatutOT.EN_REPARATION);
    }

    private OrdreTravail preventif() {
        return OrdreTravail.preventif(5L, "Changer le filtre", Set.of(TECHNICIEN), 2, RESPONSABLE, DEBUT);
    }

    private void jusquA(StatutOT cible) {
        ot.planifier(Set.of(TECHNICIEN), null, RESPONSABLE, plusTard());
        for (StatutOT statut : new StatutOT[] {StatutOT.EN_DIAGNOSTIC, StatutOT.EN_REPARATION, StatutOT.TERMINE}) {
            if (ot.getStatut() == cible) {
                return;
            }
            if (statut == StatutOT.TERMINE) {
                ot.saisirCompteRendu("Joint usé", "Joint remplacé", TECHNICIEN, plusTard());
            }
            ot.avancer(statut, null, TECHNICIEN, plusTard());
        }
    }

    private UUID demander() {
        UUID demande = UUID.randomUUID();
        ot.demanderPieces(demande, Map.of(40L, 2), plusTard());
        return demande;
    }

    private Instant plusTard() {
        minutes += 10;
        return DEBUT.plusSeconds(minutes * 60L);
    }

    private static void assertRefus(ThrowingCallable action, String code) {
        assertThatThrownBy(action)
                .isInstanceOfSatisfying(MetierException.class, e -> assertThat(e.getCode()).isEqualTo(code));
    }
}
