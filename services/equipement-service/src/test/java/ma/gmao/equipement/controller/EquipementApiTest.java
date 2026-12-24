package ma.gmao.equipement.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import ma.gmao.equipement.config.RolesKeycloakConverter;
import ma.gmao.equipement.entity.ActionEquipement;
import ma.gmao.equipement.entity.Atelier;
import ma.gmao.equipement.entity.Equipement;
import ma.gmao.equipement.entity.HistoriqueEquipement;
import ma.gmao.equipement.repository.AtelierRepository;
import ma.gmao.equipement.repository.EquipementRepository;
import ma.gmao.equipement.repository.HistoriqueEquipementRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

/** API complètes, du contrôleur à la base H2 ; chaque test est annulé à la fin (transaction). */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class EquipementApiTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private AtelierRepository ateliers;
    @Autowired
    private EquipementRepository equipements;
    @Autowired
    private HistoriqueEquipementRepository historique;

    private Atelier atelier;
    private Equipement pompe;

    @BeforeEach
    void preparer() {
        atelier = ateliers.save(new Atelier("Atelier de test", "Site de test"));
        pompe = equipements.save(new Equipement("P-102", "Pompe principale ligne 1", atelier, null, null, 1));
        equipements.save(new Equipement("C-201", "Convoyeur ligne 2", atelier, null, null, 2));
    }

    @ParameterizedTest
    @ValueSource(strings = {"RESP_MAINTENANCE", "ADMIN"})
    void creation_parUnGestionnaire_renvoie201(String role) throws Exception {
        mvc.perform(post("/api/equipements").with(role(role)).contentType(MediaType.APPLICATION_JSON)
                        .content(corps("P-300", atelier.getId(), 2)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.code").value("P-300"))
                .andExpect(jsonPath("$.atelierNom").value("Atelier de test"))
                .andExpect(jsonPath("$.site").value("Site de test"))
                .andExpect(jsonPath("$.dateMiseEnService").value("2020-03-01"))
                .andExpect(jsonPath("$.statut").value("EN_SERVICE"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"TECHNICIEN", "MAGASINIER", "SERVICE"})
    void gestion_parUnAutreRole_renvoie403(String role) throws Exception {
        String corps = corps("P-300", atelier.getId(), 2);
        for (var requete : List.of(
                post("/api/equipements").contentType(MediaType.APPLICATION_JSON).content(corps),
                put("/api/equipements/{id}", pompe.getId()).contentType(MediaType.APPLICATION_JSON).content(corps),
                patch("/api/equipements/{id}/archivage", pompe.getId()))) {
            mvc.perform(requete.with(role(role)))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.status").value(403))
                    .andExpect(jsonPath("$.code").value("ACCES_REFUSE"));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"TECHNICIEN", "RESP_MAINTENANCE", "MAGASINIER", "ADMIN"})
    void consultation_parTousLesRoles_renvoie200(String role) throws Exception {
        mvc.perform(get("/api/equipements").with(role(role)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].code").value("C-201"))
                .andExpect(jsonPath("$.content[1].code").value("P-102"))
                .andExpect(jsonPath("$.page.size").value(20))
                .andExpect(jsonPath("$.page.number").value(0))
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.page.totalPages").value(1));
        mvc.perform(get("/api/equipements/{id}", pompe.getId()).with(role(role)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.designation").value("Pompe principale ligne 1"));
        mvc.perform(get("/api/ateliers").with(role(role)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.nom == 'Atelier de test')].site").value("Site de test"));
    }

    @Test
    void liste_pourLeCompteDeServiceAnalytics_renvoie200MaisPasLaFiche() throws Exception {
        mvc.perform(get("/api/equipements").with(role("SERVICE"))).andExpect(status().isOk());
        mvc.perform(get("/api/equipements/{id}", pompe.getId()).with(role("SERVICE")))
                .andExpect(status().isForbidden());
    }

    @Test
    void appelSansJeton_renvoie401() throws Exception {
        mvc.perform(get("/api/equipements")).andExpect(status().isUnauthorized());
    }

    @Test
    void liste_appliqueLesFiltresEtLaPagination() throws Exception {
        mvc.perform(get("/api/equipements").with(role("TECHNICIEN"))
                        .param("recherche", "POMPE").param("criticite", "1").param("statut", "EN_SERVICE")
                        .param("atelierId", atelier.getId().toString()))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].code").value("P-102"));
        mvc.perform(get("/api/equipements").with(role("TECHNICIEN")).param("recherche", "%"))
                .andExpect(jsonPath("$.content", hasSize(0)));
        mvc.perform(get("/api/equipements").with(role("TECHNICIEN")).param("size", "1").param("page", "1"))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].code").value("P-102"))
                .andExpect(jsonPath("$.page.totalPages").value(2));
    }

    @Test
    void liste_quandFiltreInvalide_renvoie400() throws Exception {
        mvc.perform(get("/api/equipements").with(role("TECHNICIEN")).param("criticite", "4"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ECHOUEE"))
                .andExpect(jsonPath("$.details.criticite").value(containsString("criticité")));
        mvc.perform(get("/api/equipements").with(role("TECHNICIEN")).param("statut", "INCONNU"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.statut").exists());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 4})
    void creation_quandCriticiteHorsLimites_renvoie400(int criticite) throws Exception {
        mvc.perform(post("/api/equipements").with(role("RESP_MAINTENANCE")).contentType(MediaType.APPLICATION_JSON)
                        .content(corps("P-300", atelier.getId(), criticite)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ECHOUEE"))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.details.criticite").value(
                        "La criticité doit être 1 (critique), 2 (importante) ou 3 (secondaire)."));
    }

    @Test
    void creation_quandChampsManquantsOuJsonIllisible_renvoie400() throws Exception {
        mvc.perform(post("/api/equipements").with(role("ADMIN")).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.code").value("Le code est obligatoire."))
                .andExpect(jsonPath("$.details.designation").exists())
                .andExpect(jsonPath("$.details.atelierId").exists())
                .andExpect(jsonPath("$.details.criticite").exists());
        mvc.perform(post("/api/equipements").with(role("ADMIN")).contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ECHOUEE"))
                .andExpect(jsonPath("$.details").doesNotExist());
    }

    @Test
    void creation_quandCodeDejaUtilise_renvoie409() throws Exception {
        mvc.perform(post("/api/equipements").with(role("RESP_MAINTENANCE")).contentType(MediaType.APPLICATION_JSON)
                        .content(corps("P-102", atelier.getId(), 2)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CODE_EQUIPEMENT_DEJA_UTILISE"))
                .andExpect(jsonPath("$.message").value("Un autre équipement porte déjà le code « P-102 »."));
    }

    @Test
    void creation_quandAtelierInconnu_renvoie404() throws Exception {
        mvc.perform(post("/api/equipements").with(role("RESP_MAINTENANCE")).contentType(MediaType.APPLICATION_JSON)
                        .content(corps("P-300", 999_999L, 2)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ATELIER_INTROUVABLE"));
    }

    @Test
    void modificationPuisArchivage_sontEnregistresEtTraces() throws Exception {
        mvc.perform(put("/api/equipements/{id}", pompe.getId()).with(role("RESP_MAINTENANCE"))
                        .contentType(MediaType.APPLICATION_JSON).content(corps("P-102", atelier.getId(), 3)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.criticite").value(3))
                .andExpect(jsonPath("$.statut").value("EN_SERVICE"));
        mvc.perform(patch("/api/equipements/{id}/archivage", pompe.getId()).with(role("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("ARCHIVE"));
        mvc.perform(patch("/api/equipements/{id}/archivage", pompe.getId()).with(role("ADMIN")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EQUIPEMENT_ARCHIVE"));

        List<HistoriqueEquipement> traces = historique.findByEquipementIdOrderById(pompe.getId());
        assertThat(traces).extracting(HistoriqueEquipement::getAction)
                .containsExactly(ActionEquipement.MODIFICATION, ActionEquipement.ARCHIVAGE);
        assertThat(traces).extracting(HistoriqueEquipement::getUtilisateurId)
                .containsExactly("sub-RESP_MAINTENANCE", "sub-ADMIN");
        assertThat(traces).allSatisfy(trace -> assertThat(trace.getDateAction()).isNotNull());
    }

    @Test
    void equipementOuCheminInconnu_renvoie404AuFormatCommun() throws Exception {
        mvc.perform(get("/api/equipements/999999").with(role("TECHNICIEN")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("EQUIPEMENT_INTROUVABLE"));
        mvc.perform(get("/api/inconnu").with(role("TECHNICIEN")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("REQUETE_INVALIDE"));
    }

    /** Jeton simulé, avec les rôles là où Keycloak les place. */
    private static RequestPostProcessor role(String role) {
        return jwt()
                .jwt(jeton -> jeton.subject("sub-" + role).claim("realm_access", Map.of("roles", List.of(role))))
                .authorities(new RolesKeycloakConverter());
    }

    private static String corps(String code, Long atelierId, int criticite) {
        return """
                {"code": "%s", "designation": "Pompe principale ligne 1", "atelierId": %d,
                 "fabricant": "Fabricant A", "dateMiseEnService": "2020-03-01", "criticite": %d}
                """.formatted(code, atelierId, criticite);
    }
}
