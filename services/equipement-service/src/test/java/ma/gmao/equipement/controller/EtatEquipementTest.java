package ma.gmao.equipement.controller;

import static ma.gmao.equipement.controller.Jetons.role;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import ma.gmao.equipement.client.MaintenanceClient;
import ma.gmao.equipement.dto.HistoriquePannesDto;
import ma.gmao.equipement.entity.Atelier;
import ma.gmao.equipement.entity.Equipement;
import ma.gmao.equipement.entity.StatutEquipement;
import ma.gmao.equipement.messaging.OtConsommateur;
import ma.gmao.equipement.repository.AtelierRepository;
import ma.gmao.equipement.repository.EquipementRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** État de l'équipement selon les événements des OT, et historique lu dans Maintenance. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class EtatEquipementTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private OtConsommateur ots;
    @Autowired
    private AtelierRepository ateliers;
    @Autowired
    private EquipementRepository equipements;
    @MockitoBean
    private MaintenanceClient maintenance;

    private Equipement pompe;

    @BeforeEach
    void preparer() {
        Atelier atelier = ateliers.save(new Atelier("Atelier de test", "Site de test"));
        pompe = equipements.saveAndFlush(new Equipement("P-102", "Pompe principale", atelier, null, null, 1));
    }

    @Test
    void panneAvecArret_passeEnPanne_puisEnServiceQuandLOtEstTermine() {
        creer(1, true);
        assertThat(pompe.getStatut()).isEqualTo(StatutEquipement.EN_PANNE);
        statut(1, "EN_REPARATION");
        assertThat(pompe.getStatut()).isEqualTo(StatutEquipement.EN_PANNE);
        statut(1, "TERMINE");
        assertThat(pompe.getStatut()).isEqualTo(StatutEquipement.EN_SERVICE);
    }

    @Test
    void panneSansArret_laisseEnService() {
        creer(1, false);
        assertThat(pompe.getStatut()).isEqualTo(StatutEquipement.EN_SERVICE);
    }

    @Test
    void deuxOtAvecArret_resteEnPanneTantQuIlEnResteUn() {
        creer(1, true);
        creer(2, true);
        fermer(1, "OtAnnule");
        assertThat(pompe.getStatut()).isEqualTo(StatutEquipement.EN_PANNE);
        fermer(2, "OtAnnule");
        assertThat(pompe.getStatut()).isEqualTo(StatutEquipement.EN_SERVICE);
    }

    @Test
    void archivage_quandUnOtNEstPasCloture_estRefuse() throws Exception {
        creer(1, false);
        statut(1, "TERMINE");
        mvc.perform(patch("/api/equipements/{id}/archivage", pompe.getId()).with(role("RESP_MAINTENANCE")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EQUIPEMENT_OT_EN_COURS"));
        fermer(1, "OtCloture");
        mvc.perform(patch("/api/equipements/{id}/archivage", pompe.getId()).with(role("RESP_MAINTENANCE")))
                .andExpect(status().isOk());
    }

    @Test
    void otDUnEquipementInconnu_estIgnore() {
        envoyer("OtCree", "{\"otId\": 9, \"equipementId\": 999999, \"avecArret\": true}");
        assertThat(pompe.getStatut()).isEqualTo(StatutEquipement.EN_SERVICE);
    }

    @Test
    void historiqueDesPannes_vientDeMaintenance_ouEstMasqueSIlNeRepondPas() throws Exception {
        when(maintenance.pannes(pompe.getId())).thenReturn(List.of(new HistoriquePannesDto.Panne(3L, Instant.now(),
                "Fuite", "ELEVEE", true, 7L, "OT-0007", "CLOTURE", Instant.now())));
        mvc.perform(get("/api/equipements/{id}/pannes", pompe.getId()).with(role("TECHNICIEN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.disponible").value(true))
                .andExpect(jsonPath("$.pannes[0].otNumero").value("OT-0007"));
        when(maintenance.pannes(pompe.getId())).thenThrow(new IllegalStateException("service arrêté"));
        mvc.perform(get("/api/equipements/{id}/pannes", pompe.getId()).with(role("TECHNICIEN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.disponible").value(false))
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andExpect(jsonPath("$.pannes", hasSize(0)));
        mvc.perform(get("/api/equipements/999999/pannes").with(role("TECHNICIEN")))
                .andExpect(status().isNotFound());
    }

    private void creer(long otId, boolean avecArret) {
        envoyer("OtCree", "{\"otId\": %d, \"equipementId\": %d, \"avecArret\": %b, \"statut\": \"CREE\"}"
                .formatted(otId, pompe.getId(), avecArret));
    }

    private void statut(long otId, String nouveau) {
        envoyer("OtStatutModifie", "{\"otId\": %d, \"equipementId\": %d, \"nouveauStatut\": \"%s\"}"
                .formatted(otId, pompe.getId(), nouveau));
    }

    private void fermer(long otId, String type) {
        envoyer(type, "{\"otId\": %d, \"equipementId\": %d}".formatted(otId, pompe.getId()));
    }

    private void envoyer(String type, String contenu) {
        ots.recevoir("""
                {"eventId": "%s", "type": "%s", "occurredAt": "2026-12-16T10:00:00Z", "source": "maintenance-service",
                 "payload": %s}""".formatted(UUID.randomUUID(), type, contenu));
    }
}
