package ma.gmao.notification.controller;

import static ma.gmao.notification.controller.Jetons.role;
import static ma.gmao.notification.controller.Jetons.utilisateur;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.jayway.jsonpath.JsonPath;
import ma.gmao.notification.client.AnnuaireKeycloak;
import ma.gmao.notification.client.AnnuaireKeycloak.Utilisateur;
import ma.gmao.notification.messaging.NotificationConsommateur;
import ma.gmao.notification.messaging.NotificationConsommateur.Demande;
import ma.gmao.notification.service.NotificationService.Creee;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** Du message reçu à la lecture par son destinataire ; chaque test est annulé à la fin. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@RecordApplicationEvents
class NotificationApiTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private NotificationConsommateur consommateur;
    @Autowired
    private ApplicationEvents evenements;
    @MockitoBean
    private AnnuaireKeycloak annuaire;

    @BeforeEach
    void preparer() {
        when(annuaire.utilisateurs()).thenReturn(List.of(
                new Utilisateur("samira", "samira@exemple.ma", Set.of("RESP_MAINTENANCE")),
                new Utilisateur("nadia", "nadia@exemple.ma", Set.of("RESP_MAINTENANCE", "ADMIN")),
                new Utilisateur("youssef", "youssef@exemple.ma", Set.of("MAGASINIER"))));
    }

    @Test
    void messageUrgentPourUnRole_creeUneNotificationParUtilisateurAvecEmail() throws Exception {
        recevoir(List.of(), "RESP_MAINTENANCE", "Panne signalée", true);

        lister("samira").andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].message").value("Panne signalée"))
                .andExpect(jsonPath("$.content[0].canal").value("EMAIL"))
                .andExpect(jsonPath("$.content[0].lu").value(false));
        lister("nadia").andExpect(jsonPath("$.content", hasSize(1)));
        lister("youssef").andExpect(jsonPath("$.content", hasSize(0)));
        assertThat(evenements.stream(Creee.class).map(Creee::email))
                .containsExactlyInAnyOrder("samira@exemple.ma", "nadia@exemple.ma");
    }

    @Test
    void messageOrdinairePourUnUtilisateur_nEnvoiePasDEmail() throws Exception {
        recevoir(List.of("ahmed"), null, "OT-0007 vous est affecté.", false);
        lister("ahmed").andExpect(jsonPath("$.content[0].canal").value("IN_APP"));
        assertThat(evenements.stream(Creee.class)).singleElement()
                .satisfies(creee -> assertThat(creee.email()).isNull());
    }

    @Test
    void memeMessageRecuDeuxFois_neCreeQuUneNotification() throws Exception {
        Demande demande = new Demande(UUID.randomUUID(), "OT_AFFECTE", List.of("ahmed"), null, "Texte", false);
        consommateur.recevoir(demande);
        consommateur.recevoir(demande);
        lister("ahmed").andExpect(jsonPath("$.content", hasSize(1)));
    }

    @Test
    void lecture_metLeCompteurAJour_etResteIndividuelle() throws Exception {
        recevoir(List.of("ahmed"), null, "Première", false);
        recevoir(List.of("ahmed"), null, "Seconde", false);
        compteur("ahmed", 2);
        int id = JsonPath.read(lister("ahmed").andExpect(jsonPath("$.content[*].message",
                contains("Seconde", "Première"))).andReturn().getResponse().getContentAsString(), "$.content[0].id");

        mvc.perform(patch("/api/notifications/{id}/lu", id).with(utilisateur("karim", "TECHNICIEN")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOTIFICATION_INTROUVABLE"));
        mvc.perform(patch("/api/notifications/{id}/lu", id).with(utilisateur("ahmed", "TECHNICIEN")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.lu").value(true));
        compteur("ahmed", 1);
        mvc.perform(get("/api/notifications/moi").param("lu", "false").with(utilisateur("ahmed", "TECHNICIEN")))
                .andExpect(jsonPath("$.content[*].message", contains("Première")));
    }

    @Test
    void sansJetonOuAvecUnCompteDeService_estRefuse() throws Exception {
        mvc.perform(get("/api/notifications/moi")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/notifications/moi").with(role("SERVICE"))).andExpect(status().isForbidden());
    }

    private void recevoir(List<String> ids, String role, String texte, boolean urgente) {
        consommateur.recevoir(new Demande(UUID.randomUUID(), "TEST", ids, role, texte, urgente));
    }

    private ResultActions lister(String id) throws Exception {
        return mvc.perform(get("/api/notifications/moi").with(utilisateur(id, "TECHNICIEN")));
    }

    private void compteur(String id, int nonLues) throws Exception {
        mvc.perform(get("/api/notifications/moi/compteur").with(utilisateur(id, "TECHNICIEN")))
                .andExpect(jsonPath("$.nonLues").value(nonLues));
    }
}
