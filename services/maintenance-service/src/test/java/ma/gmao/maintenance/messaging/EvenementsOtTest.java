package ma.gmao.maintenance.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import ma.gmao.maintenance.client.AnnuaireKeycloak;
import ma.gmao.maintenance.client.BatchClient;
import ma.gmao.maintenance.dto.ChangementStatutRequete;
import ma.gmao.maintenance.dto.CompteRenduRequete;
import ma.gmao.maintenance.dto.OtPreventifRequete;
import ma.gmao.maintenance.dto.PlanificationRequete;
import ma.gmao.maintenance.dto.TechnicienDto;
import ma.gmao.maintenance.dto.ValidationRequete;
import ma.gmao.maintenance.entity.Gravite;
import ma.gmao.maintenance.entity.OrdreTravail;
import ma.gmao.maintenance.entity.Panne;
import ma.gmao.maintenance.entity.StatutOT;
import ma.gmao.maintenance.entity.TypeOT;
import ma.gmao.maintenance.messaging.EvenementsOt.OtAffectationModifiee;
import ma.gmao.maintenance.messaging.EvenementsOt.OtAnnule;
import ma.gmao.maintenance.messaging.EvenementsOt.OtCloture;
import ma.gmao.maintenance.messaging.EvenementsOt.OtCree;
import ma.gmao.maintenance.messaging.EvenementsOt.OtPrioriteModifiee;
import ma.gmao.maintenance.messaging.EvenementsOt.OtStatutModifie;
import ma.gmao.maintenance.messaging.PublicationEvenements.Fait;
import ma.gmao.maintenance.repository.OrdreTravailRepository;
import ma.gmao.maintenance.service.OtService;
import ma.gmao.maintenance.service.RappelAttenteService;
import ma.gmao.maintenance.service.Utilisateur;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.transaction.annotation.Transactional;

/** Événements publiés à chaque changement d'un OT, et effet des réservations reçues du Stock Service. */
@SpringBootTest
@Transactional
@RecordApplicationEvents
class EvenementsOtTest {

    private static final Utilisateur SAMIRA = new Utilisateur("samira", Set.of("ROLE_RESP_MAINTENANCE"));

    @Autowired
    private OtService service;
    @Autowired
    private OrdreTravailRepository ots;
    @Autowired
    private ReservationConsommateur reservations;
    @Autowired
    private ApplicationEvents evenements;
    @Autowired
    private RappelAttenteService rappels;
    @MockitoBean
    private AnnuaireKeycloak annuaire;
    @MockitoBean
    private BatchClient batch;

    private OrdreTravail ot;

    @BeforeEach
    void preparer() {
        when(annuaire.techniciens()).thenReturn(List.of(new TechnicienDto("ahmed", "ahmed", "Ahmed", "A.")));
        ot = ots.saveAndFlush(new OrdreTravail(
                new Panne(5L, "Fuite", Gravite.MOYENNE, true, Instant.now(), "omar"), 2));
    }

    @Test
    void planification_publieAffectationStatutEtPriorite() {
        service.planifier(ot.getId(), new PlanificationRequete(Set.of("ahmed"), 1), SAMIRA);

        assertThat(contenus()).hasSize(3);
        assertThat(contenus().get(0)).isEqualTo(new OtAffectationModifiee(ot.getId(), List.of("ahmed"), "samira"));
        assertThat(contenus().get(1)).isInstanceOfSatisfying(OtStatutModifie.class, statut -> {
            assertThat(statut.ancienStatut()).isEqualTo(StatutOT.CREE);
            assertThat(statut.nouveauStatut()).isEqualTo(StatutOT.PLANIFIE);
            assertThat(statut.auteurId()).isEqualTo("samira");
            assertThat(statut.avecArret()).isTrue();
        });
        assertThat(contenus().get(2)).isEqualTo(new OtPrioriteModifiee(ot.getId(), 2, 1, "samira"));
        assertThat(evenements.stream(Fait.class)).allSatisfy(fait -> {
            assertThat(fait.topic()).isEqualTo("ot-events");
            assertThat(fait.cle()).isEqualTo(ot.getId().toString());
        });
    }

    @Test
    void preventif_estPublieSansPanneNiArret() {
        service.creerPreventif(new OtPreventifRequete(5L, "Changer le filtre", Set.of("ahmed"), 3), SAMIRA);

        assertThat(contenus()).singleElement().isInstanceOfSatisfying(OtCree.class, cree -> {
            assertThat(cree.type()).isEqualTo(TypeOT.PREVENTIF);
            assertThat(cree.statut()).isEqualTo(StatutOT.PLANIFIE);
            assertThat(cree.avecArret()).isFalse();
            assertThat(cree.panneId()).isNull();
            assertThat(cree.dateDeclaration()).isNull();
            assertThat(cree.technicienIds()).containsExactly("ahmed");
            assertThat(cree.auteurId()).isEqualTo("samira");
        });
    }

    @Test
    void clotureEtAnnulation_ontLeurPropreEvenement() {
        jusquAuDiagnostic();
        avancer(StatutOT.EN_REPARATION);
        service.saisirCompteRendu(ot.getId(), new CompteRenduRequete("Joint usé", "Remplacé"), SAMIRA);
        avancer(StatutOT.TERMINE);
        service.decider(ot.getId(), new ValidationRequete(ValidationRequete.Decision.VALIDER, null), SAMIRA);
        assertThat(contenus().getLast()).isInstanceOf(OtCloture.class);

        OrdreTravail doublon = ots.saveAndFlush(new OrdreTravail(
                new Panne(6L, "Fuite", Gravite.FAIBLE, false, Instant.now(), "omar"), 2));
        service.annuler(doublon.getId(), "Doublon", SAMIRA);
        assertThat(contenus().getLast()).isInstanceOfSatisfying(OtAnnule.class, annule -> {
            assertThat(annule.motif()).isEqualTo("Doublon");
            assertThat(annule.ancienStatut()).isEqualTo(StatutOT.CREE);
            assertThat(annule.avecArret()).isFalse();
        });
    }

    @Test
    void reservationPartielle_passeOtEnAttente_puisReservationCompleteAutoriseLaReparation() {
        jusquAuDiagnostic();
        reservations.recevoir(message("ReservationPartielle"));

        assertThat(ot.getStatut()).isEqualTo(StatutOT.EN_ATTENTE_PIECE);
        assertThat(contenus().getLast()).isInstanceOfSatisfying(OtStatutModifie.class, statut -> {
            assertThat(statut.nouveauStatut()).isEqualTo(StatutOT.EN_ATTENTE_PIECE);
            assertThat(statut.auteurId()).isNull();
        });

        int publies = contenus().size();
        reservations.recevoir(message("ReservationComplete"));
        assertThat(ot.getStatut()).isEqualTo(StatutOT.EN_ATTENTE_PIECE);
        assertThat(ot.isPiecesManquantes()).isFalse();
        assertThat(contenus()).hasSize(publies);
        avancer(StatutOT.EN_REPARATION);
    }

    @Test
    void techniciensEtResponsable_sontPrevenusAuBonMoment() {
        jusquAuDiagnostic();
        assertThat(notifications()).containsExactly("technicien.ot-affecte");
        reservations.recevoir(message("ReservationComplete"));
        avancer(StatutOT.EN_REPARATION);
        service.saisirCompteRendu(ot.getId(), new CompteRenduRequete("Joint usé", "Remplacé"), SAMIRA);
        avancer(StatutOT.TERMINE);
        service.decider(ot.getId(), new ValidationRequete(ValidationRequete.Decision.RENVOYER, "À préciser"), SAMIRA);
        assertThat(notifications()).containsExactly("technicien.ot-affecte", "technicien.pieces-pretes",
                "maintenance.ot-a-valider", "technicien.compte-rendu-renvoye");
        assertThat(evenements.stream(Notifications.Envoi.class).toList().getLast().message().destinataireIds())
                .containsExactly("ahmed");
    }

    @Test
    void attenteTropLongue_estSignaleeUneSeuleFois_avecLeDelaiDuBatchOu24Heures() {
        jusquAuDiagnostic();
        reservations.recevoir(message("ReservationPartielle"));
        ots.saveAndFlush(ot);
        when(batch.parametres("maintenance.delai-rappel-attente-heures"))
                .thenThrow(new IllegalStateException("service arrêté"));
        rappels.rappeler();
        assertThat(notifications()).doesNotContain("maintenance.ot-attente-piece-prolongee");

        doReturn(List.of(new BatchClient.Parametre("maintenance.delai-rappel-attente-heures", "0")))
                .when(batch).parametres("maintenance.delai-rappel-attente-heures");
        rappels.rappeler();
        rappels.rappeler();
        assertThat(notifications()).filteredOn("maintenance.ot-attente-piece-prolongee"::equals).hasSize(1);
        assertThat(evenements.stream(Notifications.Envoi.class).toList().getLast().message().urgente()).isTrue();
    }

    private List<String> notifications() {
        return evenements.stream(Notifications.Envoi.class).map(Notifications.Envoi::cle).toList();
    }

    private void jusquAuDiagnostic() {
        service.planifier(ot.getId(), new PlanificationRequete(Set.of("ahmed"), null), SAMIRA);
        avancer(StatutOT.EN_DIAGNOSTIC);
    }

    private void avancer(StatutOT statut) {
        service.avancer(ot.getId(), new ChangementStatutRequete(statut, null), SAMIRA);
    }

    private String message(String type) {
        return """
                {"eventId": "%s", "type": "%s", "occurredAt": "2026-12-16T10:00:00Z", "source": "stock-service",
                 "payload": {"otId": %d, "cause": "DEMANDE", "lignes": []}}
                """.formatted(UUID.randomUUID(), type, ot.getId());
    }

    private List<Object> contenus() {
        return evenements.stream(Fait.class).map(Fait::contenu).toList();
    }
}
