package ma.gmao.maintenance.controller;

import static ma.gmao.maintenance.controller.Jetons.role;
import static ma.gmao.maintenance.controller.Jetons.utilisateur;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import com.jayway.jsonpath.JsonPath;
import feign.FeignException;
import feign.Request;
import ma.gmao.maintenance.client.AnnuaireKeycloak;
import ma.gmao.maintenance.client.EquipementClient;
import ma.gmao.maintenance.client.EquipementClient.Equipement;
import ma.gmao.maintenance.client.EquipementClient.LigneNomenclature;
import ma.gmao.maintenance.client.StockClient;
import ma.gmao.maintenance.dto.TechnicienDto;
import ma.gmao.maintenance.repository.OrdreTravailRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

/** API complètes, du contrôleur à la base H2 ; les autres services et Keycloak sont simulés. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class MaintenanceApiTest {

    private static final String AHMED = "id-ahmed";
    private static final String KARIM = "id-karim";
    private static final long POMPE = 5;

    @Autowired
    private MockMvc mvc;
    @Autowired
    private OrdreTravailRepository ots;
    @MockitoBean
    private EquipementClient equipements;
    @MockitoBean
    private StockClient stock;
    @MockitoBean
    private AnnuaireKeycloak annuaire;

    private final RequestPostProcessor ahmed = utilisateur(AHMED, "TECHNICIEN");
    private final RequestPostProcessor responsable = role("RESP_MAINTENANCE");

    @BeforeEach
    void preparer() {
        when(equipements.lire(anyLong())).thenReturn(new Equipement(POMPE, "P-102", 3, "EN_SERVICE"));
        when(annuaire.techniciens()).thenReturn(List.of(new TechnicienDto(AHMED, "ahmed", "Ahmed", "A."),
                new TechnicienDto(KARIM, "karim", "Karim", "K.")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"TECHNICIEN", "RESP_MAINTENANCE", "ADMIN"})
    void signalement_creeLaPanneEtSonOt(String role) throws Exception {
        signaler(role(role), false, "ELEVEE")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.panne.equipementId").value(POMPE))
                .andExpect(jsonPath("$.panne.declarantId").value("sub-" + role))
                .andExpect(jsonPath("$.ot.type").value("CORRECTIF"))
                .andExpect(jsonPath("$.ot.statut").value("CREE"))
                .andExpect(jsonPath("$.ot.priorite").value(2))
                .andExpect(jsonPath("$.ot.numero").value(matchesPattern("OT-\\d{4,}")));
    }

    @Test
    void signalement_parUnMagasinier_renvoie403() throws Exception {
        erreur(signaler(role("MAGASINIER"), false, "FAIBLE"), 403, "ACCES_REFUSE");
    }

    @Test
    void signalement_quandOtDejaEnCours_estRefuseSaufConfirmation() throws Exception {
        int premier = creerOt();
        erreur(signaler(ahmed, false, "FAIBLE"), 409, "OT_DEJA_EN_COURS")
                .andExpect(jsonPath("$.details.otId").value(premier))
                .andExpect(jsonPath("$.details.numero").value("OT-%04d".formatted(premier)));
        signaler(ahmed, true, "FAIBLE").andExpect(status().isCreated());
    }

    @Test
    void signalement_quandOtPrecedentAnnule_estAccepte() throws Exception {
        action(post("/api/ot/{id}/annulation", creerOt()), responsable, "{\"motif\": \"Fausse alerte\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("ANNULE"))
                .andExpect(jsonPath("$.historique[1].commentaire").value("Fausse alerte"));
        signaler(ahmed, false, "FAIBLE").andExpect(status().isCreated());
    }

    @Test
    void signalement_quandEquipementServiceNeRepondPas_prendLaPrioriteNormale() throws Exception {
        when(equipements.lire(POMPE)).thenThrow(new IllegalStateException("service arrêté"));
        signaler(ahmed, false, "ELEVEE").andExpect(status().isCreated()).andExpect(jsonPath("$.ot.priorite").value(2));
    }

    @Test
    void signalement_surUnEquipementInconnuOuArchive_estRefuse() throws Exception {
        when(equipements.lire(POMPE)).thenThrow(introuvable());
        erreur(signaler(ahmed, false, "FAIBLE"), 404, "EQUIPEMENT_INTROUVABLE");
        doReturn(new Equipement(POMPE, "P-102", 1, "ARCHIVE")).when(equipements).lire(POMPE);
        erreur(signaler(ahmed, false, "FAIBLE"), 409, "EQUIPEMENT_ARCHIVE");
        assertThat(ots.findAll()).isEmpty();
    }

    @Test
    void preventif_estPlanifieEtVisibleParSonTechnicien() throws Exception {
        String ot = creerPreventif(responsable, AHMED).andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("PREVENTIF"))
                .andExpect(jsonPath("$.statut").value("PLANIFIE"))
                .andExpect(jsonPath("$.priorite").value(3))
                .andExpect(jsonPath("$.description").value("Changer le filtre"))
                .andExpect(jsonPath("$.panne").isEmpty())
                .andReturn().getResponse().getContentAsString();
        int id = JsonPath.read(ot, "$.id");
        lire(id, ahmed).andExpect(status().isOk());
        repondreStock(true);
        demanderPieces(id, ahmed).andExpect(status().isOk()).andExpect(jsonPath("$.otStatut").value("PLANIFIE"));
        mvc.perform(get("/api/ot").param("type", "PREVENTIF").with(responsable))
                .andExpect(jsonPath("$.content[*].id", contains(id)));
    }

    @Test
    void preventif_refuseRoleTechnicienInconnuEtEquipementArchive() throws Exception {
        erreur(creerPreventif(ahmed, AHMED), 403, "ACCES_REFUSE");
        erreur(creerPreventif(responsable, "inconnu"), 404, "TECHNICIEN_INTROUVABLE");
        erreur(action(post("/api/ot"), responsable, "{}"), 400, "VALIDATION_ECHOUEE")
                .andExpect(jsonPath("$.details.technicienIds").exists());
        when(equipements.lire(POMPE)).thenReturn(new Equipement(POMPE, "P-102", 1, "ARCHIVE"));
        erreur(creerPreventif(responsable, AHMED), 409, "EQUIPEMENT_ARCHIVE");
    }

    private ResultActions creerPreventif(RequestPostProcessor auteur, String technicien) throws Exception {
        return action(post("/api/ot"), auteur, "{\"equipementId\": %d, \"description\": \"Changer le filtre\", "
                .formatted(POMPE) + "\"technicienIds\": [\"" + technicien + "\"], \"priorite\": 3}");
    }

    @Test
    void signalement_quandChampsManquants_renvoie400() throws Exception {
        erreur(action(post("/api/pannes"), ahmed, "{}"), 400, "VALIDATION_ECHOUEE")
                .andExpect(jsonPath("$.details.equipementId").exists())
                .andExpect(jsonPath("$.details.description").exists())
                .andExpect(jsonPath("$.details.gravite").exists())
                .andExpect(jsonPath("$.details.avecArret").exists());
    }

    @Test
    void parcoursComplet_duSignalementALaCloture() throws Exception {
        int ot = creerOt();
        planifier(ot, responsable, AHMED).andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("PLANIFIE"))
                .andExpect(jsonPath("$.technicienIds", contains(AHMED)));
        avancer(ot, ahmed, "EN_DIAGNOSTIC").andExpect(status().isOk());
        repondreStock(true);
        demanderPieces(ot, ahmed).andExpect(status().isOk())
                .andExpect(jsonPath("$.etat").value("COMPLETE"))
                .andExpect(jsonPath("$.otStatut").value("EN_DIAGNOSTIC"))
                .andExpect(jsonPath("$.lignes[0].quantiteReservee").value(2));
        avancer(ot, ahmed, "EN_REPARATION").andExpect(status().isOk());
        erreur(avancer(ot, ahmed, "TERMINE"), 409, "COMPTE_RENDU_ABSENT");
        rediger(ot, ahmed).andExpect(status().isOk()).andExpect(jsonPath("$.statut").value("A_VALIDER"));
        avancer(ot, ahmed, "TERMINE").andExpect(status().isOk());

        erreur(decider(ot, "RENVOYER", " "), 400, "COMMENTAIRE_OBLIGATOIRE");
        decider(ot, "RENVOYER", "Préciser la cause").andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("TERMINE"))
                .andExpect(jsonPath("$.compteRendu.commentaireRenvoi").value("Préciser la cause"));
        rediger(ot, ahmed).andExpect(status().isOk());
        decider(ot, "VALIDER", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("CLOTURE"))
                .andExpect(jsonPath("$.dateCloture").isNotEmpty())
                .andExpect(jsonPath("$.compteRendu.statut").value("VALIDE"))
                .andExpect(jsonPath("$.historique", hasSize(6)))
                .andExpect(jsonPath("$.historique[2].utilisateurId").value(AHMED));
    }

    @Test
    void demandeDePieces_quandUnePieceManque_passeOtEnAttente() throws Exception {
        int ot = otEnDiagnostic();
        repondreStock(false);
        demanderPieces(ot, ahmed).andExpect(status().isOk())
                .andExpect(jsonPath("$.etat").value("PARTIELLE"))
                .andExpect(jsonPath("$.otStatut").value("EN_ATTENTE_PIECE"));
        erreur(avancer(ot, ahmed, "EN_REPARATION"), 409, "PIECES_MANQUANTES");
    }

    @Test
    void demandeDePieces_quandStockNeRepondPas_estGardeeEnAttenteDEnvoi() throws Exception {
        int ot = otEnDiagnostic();
        when(stock.reserver(any())).thenThrow(new IllegalStateException("service arrêté"));
        demanderPieces(ot, ahmed).andExpect(status().isAccepted())
                .andExpect(jsonPath("$.etat").value("EN_ATTENTE_ENVOI"))
                .andExpect(jsonPath("$.lignes[0].quantiteDemandee").value(2))
                .andExpect(jsonPath("$.lignes[0].reservationId").isEmpty());
        lire(ot, ahmed).andExpect(jsonPath("$.besoins[0].etatEnvoi").value("EN_ATTENTE_ENVOI"))
                .andExpect(jsonPath("$.piecesManquantes").value(true));
    }

    @Test
    void demandeDePieces_quandPieceInconnue_neLaisseAucunBesoin() throws Exception {
        int ot = otEnDiagnostic();
        when(stock.reserver(any())).thenThrow(introuvable());
        erreur(demanderPieces(ot, ahmed), 404, "PIECE_INTROUVABLE");
        lire(ot, ahmed).andExpect(jsonPath("$.besoins", hasSize(0)));
    }

    @Test
    void piecesProposees_viennentDeLaNomenclatureOuSontIndisponibles() throws Exception {
        int ot = otEnDiagnostic();
        when(equipements.nomenclature(POMPE)).thenReturn(List.of(new LigneNomenclature(40L, 2)));
        mvc.perform(get("/api/ot/{id}/pieces-proposees", ot).with(ahmed))
                .andExpect(jsonPath("$.disponible").value(true))
                .andExpect(jsonPath("$.pieces[0].pieceId").value(40));
        when(equipements.nomenclature(POMPE)).thenThrow(new IllegalStateException("service arrêté"));
        mvc.perform(get("/api/ot/{id}/pieces-proposees", ot).with(ahmed))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.disponible").value(false))
                .andExpect(jsonPath("$.pieces", hasSize(0)));
    }

    @Test
    void technicien_neVoitEtNeModifieQueSesOt() throws Exception {
        int sien = otEnDiagnostic();
        int autre = JsonPath.read(signaler(responsable, true, "FAIBLE").andReturn().getResponse()
                .getContentAsString(), "$.ot.id");
        planifier(autre, responsable, KARIM);
        mvc.perform(get("/api/ot").with(ahmed).param("technicienId", KARIM))
                .andExpect(jsonPath("$.content[*].id", contains(sien)));
        erreur(lire(autre, ahmed), 403, "OT_NON_AFFECTE");
        erreur(avancer(autre, ahmed, "EN_DIAGNOSTIC"), 403, "OT_NON_AFFECTE");
        erreur(demanderPieces(autre, ahmed), 403, "OT_NON_AFFECTE");
        erreur(rediger(autre, ahmed), 403, "OT_NON_AFFECTE");
        lire(autre, role("MAGASINIER")).andExpect(status().isOk());
    }

    @Test
    void liste_estTrieeParPrioriteEtFiltree() throws Exception {
        int normal = creerOt();
        when(equipements.lire(8L)).thenReturn(new Equipement(8L, "P-200", 1, "EN_SERVICE"));
        int urgent = JsonPath.read(action(post("/api/pannes"), ahmed, panne(8, "FAIBLE")).andReturn()
                .getResponse().getContentAsString(), "$.ot.id");
        planifier(urgent, responsable, KARIM);
        mvc.perform(get("/api/ot").with(responsable))
                .andExpect(jsonPath("$.content[*].id", contains(urgent, normal)))
                .andExpect(jsonPath("$.page.totalElements").value(2));
        mvc.perform(get("/api/ot").with(responsable).param("statut", "CREE", "ANNULE"))
                .andExpect(jsonPath("$.content[*].id", contains(normal)));
        mvc.perform(get("/api/ot").with(responsable).param("technicienId", KARIM).param("type", "CORRECTIF"))
                .andExpect(jsonPath("$.content[*].id", contains(urgent)));
    }

    @Test
    void planification_changeLaPriorite_etRefuseUnTechnicienInconnu() throws Exception {
        int ot = creerOt();
        action(put("/api/ot/{id}/planification", ot), responsable,
                "{\"technicienIds\": [\"" + AHMED + "\", \"" + KARIM + "\"], \"priorite\": 1}")
                .andExpect(jsonPath("$.priorite").value(1))
                .andExpect(jsonPath("$.affectations", hasSize(2)));
        erreur(planifier(ot, responsable, "inconnu"), 404, "TECHNICIEN_INTROUVABLE");
        erreur(action(put("/api/ot/{id}/planification", ot), responsable, "{\"technicienIds\": []}"), 400,
                "VALIDATION_ECHOUEE");
    }

    @ParameterizedTest
    @CsvSource({"TECHNICIEN, planification", "MAGASINIER, planification", "TECHNICIEN, validation",
            "MAGASINIER, annulation", "MAGASINIER, statut", "RESP_MAINTENANCE, compte-rendu"})
    void action_parUnRoleNonAutorise_renvoie403(String role, String action) throws Exception {
        Map<String, String> corps = Map.of(
                "planification", "{\"technicienIds\": [\"x\"]}",
                "validation", "{\"decision\": \"VALIDER\"}",
                "annulation", "{\"motif\": \"x\"}",
                "statut", "{\"statut\": \"EN_DIAGNOSTIC\"}",
                "compte-rendu", "{\"cause\": \"x\", \"actions\": \"x\"}");
        String chemin = "/api/ot/" + creerOt() + "/" + action;
        MockHttpServletRequestBuilder requete = switch (action) {
            case "statut" -> patch(chemin);
            case "planification", "compte-rendu" -> put(chemin);
            default -> post(chemin);
        };
        erreur(action(requete, role(role), corps.get(action)), 403, "ACCES_REFUSE");
    }

    @Test
    void techniciens_sontReservesAuResponsable() throws Exception {
        mvc.perform(get("/api/techniciens").with(responsable)).andExpect(jsonPath("$[0].username").value("ahmed"));
        erreur(mvc.perform(get("/api/techniciens").with(ahmed)), 403, "ACCES_REFUSE");
    }

    @Test
    void historiqueDesPannes_estDonneParEquipement() throws Exception {
        int ot = creerOt();
        mvc.perform(get("/internal/pannes").with(role("MAGASINIER")).param("equipementId", "" + POMPE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].otId").value(ot))
                .andExpect(jsonPath("$[0].avecArret").value(true))
                .andExpect(jsonPath("$[0].otStatut").value("CREE"));
        mvc.perform(get("/internal/pannes").with(role("ADMIN")).param("equipementId", "99"))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void otInconnuOuSansJeton_estRefuse() throws Exception {
        erreur(lire(999_999, responsable), 404, "OT_INTROUVABLE");
        mvc.perform(get("/api/ot")).andExpect(status().isUnauthorized());
    }

    private int creerOt() throws Exception {
        return JsonPath.read(signaler(ahmed, false, "FAIBLE").andReturn().getResponse().getContentAsString(),
                "$.ot.id");
    }

    private int otEnDiagnostic() throws Exception {
        int ot = creerOt();
        planifier(ot, responsable, AHMED);
        avancer(ot, ahmed, "EN_DIAGNOSTIC").andExpect(status().isOk());
        return ot;
    }

    private void repondreStock(boolean complete) {
        when(stock.reserver(any())).thenAnswer(appel -> {
            StockClient.Demande demande = appel.getArgument(0);
            return new StockClient.Resultat(demande.demandeId(), complete, demande.lignes().stream()
                    .map(ligne -> new StockClient.LigneResultat(1L, ligne.pieceId(), ligne.quantite(),
                            complete ? ligne.quantite() : 0, complete ? 0 : ligne.quantite()))
                    .toList());
        });
    }

    private ResultActions signaler(RequestPostProcessor auteur, boolean confirmer, String gravite) throws Exception {
        return action(post("/api/pannes").param("confirmer", "" + confirmer), auteur, panne(POMPE, gravite));
    }

    private static String panne(long equipementId, String gravite) {
        return "{\"equipementId\": %d, \"description\": \"Fuite\", \"gravite\": \"%s\", \"avecArret\": true}"
                .formatted(equipementId, gravite);
    }

    private ResultActions lire(int ot, RequestPostProcessor auteur) throws Exception {
        return mvc.perform(get("/api/ot/{id}", ot).with(auteur));
    }

    private ResultActions planifier(int ot, RequestPostProcessor auteur, String technicien) throws Exception {
        return action(put("/api/ot/{id}/planification", ot), auteur,
                "{\"technicienIds\": [\"" + technicien + "\"]}");
    }

    private ResultActions avancer(int ot, RequestPostProcessor auteur, String statut) throws Exception {
        return action(patch("/api/ot/{id}/statut", ot), auteur, "{\"statut\": \"" + statut + "\"}");
    }

    private ResultActions demanderPieces(int ot, RequestPostProcessor auteur) throws Exception {
        return action(post("/api/ot/{id}/besoins-pieces", ot), auteur,
                "{\"lignes\": [{\"pieceId\": 40, \"quantite\": 2}]}");
    }

    private ResultActions rediger(int ot, RequestPostProcessor auteur) throws Exception {
        return action(put("/api/ot/{id}/compte-rendu", ot), auteur,
                "{\"cause\": \"Joint usé\", \"actions\": \"Joint remplacé\"}");
    }

    private ResultActions decider(int ot, String decision, String commentaire) throws Exception {
        String champ = commentaire == null ? "null" : "\"" + commentaire + "\"";
        return action(post("/api/ot/{id}/validation", ot), responsable,
                "{\"decision\": \"%s\", \"commentaire\": %s}".formatted(decision, champ));
    }

    private ResultActions action(MockHttpServletRequestBuilder requete, RequestPostProcessor auteur, String corps)
            throws Exception {
        return mvc.perform(requete.with(auteur).contentType(MediaType.APPLICATION_JSON).content(corps));
    }

    private static FeignException.NotFound introuvable() {
        return new FeignException.NotFound("404", Request.create(Request.HttpMethod.GET, "/", Map.of(), null,
                StandardCharsets.UTF_8, null), null, Map.of());
    }

    private static ResultActions erreur(ResultActions reponse, int statut, String code) throws Exception {
        return reponse.andExpect(status().is(statut)).andExpect(jsonPath("$.code").value(code));
    }
}
