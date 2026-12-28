package ma.gmao.maintenance.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import ma.gmao.maintenance.client.AnnuaireKeycloak;
import ma.gmao.maintenance.dto.ChangementStatutRequete;
import ma.gmao.maintenance.dto.CompteRenduRequete;
import ma.gmao.maintenance.dto.PlanificationRequete;
import ma.gmao.maintenance.dto.TechnicienDto;
import ma.gmao.maintenance.dto.ValidationRequete;
import ma.gmao.maintenance.entity.Gravite;
import ma.gmao.maintenance.entity.OrdreTravail;
import ma.gmao.maintenance.entity.Panne;
import ma.gmao.maintenance.entity.StatutOT;
import ma.gmao.maintenance.messaging.EvenementsOt.OtAffectationModifiee;
import ma.gmao.maintenance.messaging.EvenementsOt.OtAnnule;
import ma.gmao.maintenance.messaging.EvenementsOt.OtCloture;
import ma.gmao.maintenance.messaging.EvenementsOt.OtPrioriteModifiee;
import ma.gmao.maintenance.messaging.EvenementsOt.OtStatutModifie;
import ma.gmao.maintenance.messaging.PublicationEvenements.Fait;
import ma.gmao.maintenance.repository.OrdreTravailRepository;
import ma.gmao.maintenance.service.OtService;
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
    @MockitoBean
    private AnnuaireKeycloak annuaire;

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
