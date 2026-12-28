package ma.gmao.equipement.controller;

import static ma.gmao.equipement.controller.Jetons.role;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ma.gmao.equipement.entity.ActionEquipement;
import ma.gmao.equipement.entity.Atelier;
import ma.gmao.equipement.entity.Equipement;
import ma.gmao.equipement.entity.HistoriqueEquipement;
import ma.gmao.equipement.entity.LigneNomenclature;
import ma.gmao.equipement.repository.AtelierRepository;
import ma.gmao.equipement.repository.EquipementRepository;
import ma.gmao.equipement.repository.HistoriqueEquipementRepository;
import ma.gmao.equipement.repository.LigneNomenclatureRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** API de la nomenclature, du contrôleur à la base H2 ; chaque test est annulé à la fin (transaction). */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class NomenclatureApiTest {

    private static final long ROULEMENT = 40;
    private static final long GARNITURE = 41;
    private static final long JOINT = 42;

    @Autowired
    private MockMvc mvc;
    @Autowired
    private AtelierRepository ateliers;
    @Autowired
    private EquipementRepository equipements;
    @Autowired
    private LigneNomenclatureRepository lignes;
    @Autowired
    private HistoriqueEquipementRepository historique;

    private Equipement pompe;
    private Equipement convoyeur;
    private LigneNomenclature roulements;

    /** La pompe contient 2 roulements ; la nomenclature du convoyeur est vide. */
    @BeforeEach
    void preparer() {
        Atelier atelier = ateliers.save(new Atelier("Atelier de test", "Site de test"));
        pompe = equipements.save(new Equipement("P-102", "Pompe principale ligne 1", atelier, null, null, 1));
        convoyeur = equipements.save(new Equipement("C-201", "Convoyeur ligne 2", atelier, null, null, 2));
        roulements = lignes.save(new LigneNomenclature(pompe, ROULEMENT, 2));
    }

    @ParameterizedTest
    @ValueSource(strings = {"TECHNICIEN", "RESP_MAINTENANCE", "MAGASINIER", "ADMIN"})
    void consultation_parTousLesRoles_renvoie200(String role) throws Exception {
        lister(role, pompe)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(roulements.getId()))
                .andExpect(jsonPath("$[0].pieceId").value(ROULEMENT))
                .andExpect(jsonPath("$[0].quantiteMontee").value(2));
        lister(role, convoyeur).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"RESP_MAINTENANCE", "ADMIN"})
    void ajoutPuisRetrait_parUnGestionnaire_sontEnregistresEtTraces(String role) throws Exception {
        ajouter(role, pompe, GARNITURE, "1")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.pieceId").value(GARNITURE))
                .andExpect(jsonPath("$.quantiteMontee").value(1));
        retirer(role, pompe, roulements.getId()).andExpect(status().isNoContent());

        lister(role, pompe)
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].pieceId").value(GARNITURE));
        assertThat(historique.findByEquipementIdOrderById(pompe.getId()))
                .extracting(HistoriqueEquipement::getAction, HistoriqueEquipement::getPieceId,
                        HistoriqueEquipement::getQuantiteMontee, HistoriqueEquipement::getUtilisateurId)
                .containsExactly(
                        tuple(ActionEquipement.AJOUT_PIECE, GARNITURE, 1, "sub-" + role),
                        tuple(ActionEquipement.RETRAIT_PIECE, ROULEMENT, 2, "sub-" + role));
    }

    @ParameterizedTest
    @ValueSource(strings = {"TECHNICIEN", "MAGASINIER", "SERVICE"})
    void ajoutEtRetrait_parUnAutreRole_renvoient403(String role) throws Exception {
        erreur(ajouter(role, pompe, GARNITURE, "1"), 403, "ACCES_REFUSE");
        erreur(retirer(role, pompe, roulements.getId()), 403, "ACCES_REFUSE");
        assertThat(lignes.findByEquipementIdOrderById(pompe.getId())).containsExactly(roulements);
    }

    @Test
    void appelSansJeton_renvoie401() throws Exception {
        mvc.perform(get("/api/equipements/{id}/nomenclature", pompe.getId())).andExpect(status().isUnauthorized());
    }

    @Test
    void ajout_quandPieceDejaPresente_renvoie409MaisResteLibreSurUnAutreEquipement() throws Exception {
        erreur(ajouter("RESP_MAINTENANCE", pompe, ROULEMENT, "4"), 409, "PIECE_DEJA_DANS_NOMENCLATURE");
        ajouter("RESP_MAINTENANCE", convoyeur, ROULEMENT, "4").andExpect(status().isCreated());
    }

    @Test
    void retrait_quandLigneInconnueOuDUnAutreEquipement_renvoie404() throws Exception {
        erreur(retirer("RESP_MAINTENANCE", pompe, 999_999L), 404, "LIGNE_NOMENCLATURE_INTROUVABLE");
        erreur(retirer("RESP_MAINTENANCE", convoyeur, roulements.getId()), 404, "LIGNE_NOMENCLATURE_INTROUVABLE");
        assertThat(lignes.findByEquipementIdOrderById(pompe.getId())).containsExactly(roulements);
    }

    @Test
    void equipementInconnu_renvoie404() throws Exception {
        String chemin = "/api/equipements/999999/nomenclature";
        erreur(mvc.perform(get(chemin).with(role("ADMIN"))), 404, "EQUIPEMENT_INTROUVABLE");
        erreur(mvc.perform(post(chemin).with(role("ADMIN")).contentType(MediaType.APPLICATION_JSON)
                .content(corps(GARNITURE, "1"))), 404, "EQUIPEMENT_INTROUVABLE");
        erreur(mvc.perform(delete(chemin + "/1").with(role("ADMIN"))), 404, "EQUIPEMENT_INTROUVABLE");
    }

    @Test
    void ajout_quandChampsManquantsOuQuantiteNulle_renvoie400() throws Exception {
        erreur(ajouter("ADMIN", pompe, GARNITURE, "0"), 400, "VALIDATION_ECHOUEE")
                .andExpect(jsonPath("$.details.quantiteMontee").value("La quantité montée doit être d'au moins 1."));
        erreur(mvc.perform(post("/api/equipements/{id}/nomenclature", pompe.getId()).with(role("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON).content("{}")), 400, "VALIDATION_ECHOUEE")
                .andExpect(jsonPath("$.details.pieceId").value("La pièce est obligatoire."))
                .andExpect(jsonPath("$.details.quantiteMontee").value("La quantité montée est obligatoire."));
    }

    /** Roulement : pompe (1) et climatisation (3). Joint : convoyeur (2). La pompe archivée (1) ne compte pas. */
    @Test
    void criticitesPieces_prendLaPlusGraveSansLesEquipementsArchives() throws Exception {
        Equipement climatisation = equipements.save(
                new Equipement("CL-01", "Climatisation des bureaux", pompe.getAtelier(), null, null, 3));
        Equipement archive = new Equipement("P-001", "Ancienne pompe", pompe.getAtelier(), null, null, 1);
        archive.archiver();
        equipements.save(archive);
        lignes.save(new LigneNomenclature(climatisation, ROULEMENT, 1));
        lignes.save(new LigneNomenclature(archive, ROULEMENT, 1));
        lignes.save(new LigneNomenclature(archive, GARNITURE, 1));
        lignes.save(new LigneNomenclature(convoyeur, JOINT, 4));
        lignes.save(new LigneNomenclature(archive, JOINT, 4));

        mvc.perform(get("/internal/nomenclatures").with(role("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].pieceId").value(ROULEMENT))
                .andExpect(jsonPath("$[0].criticite").value(1))
                .andExpect(jsonPath("$[0].equipementIds", contains(
                        pompe.getId().intValue(), climatisation.getId().intValue())))
                .andExpect(jsonPath("$[1].pieceId").value(JOINT))
                .andExpect(jsonPath("$[1].criticite").value(2))
                .andExpect(jsonPath("$[1].equipementIds", contains(convoyeur.getId().intValue())));
    }

    @ParameterizedTest
    @ValueSource(strings = {"TECHNICIEN", "RESP_MAINTENANCE", "MAGASINIER", "SERVICE"})
    void criticitesPieces_parUnAutreRole_renvoie403(String role) throws Exception {
        erreur(mvc.perform(get("/internal/nomenclatures").with(role(role))), 403, "ACCES_REFUSE");
    }

    @Test
    void ajout_quandQuantiteDecimale_estRefuseEtNonArrondi() throws Exception {
        erreur(ajouter("ADMIN", pompe, GARNITURE, "1.5"), 400, "VALIDATION_ECHOUEE");
    }

    private ResultActions lister(String role, Equipement equipement) throws Exception {
        return mvc.perform(get("/api/equipements/{id}/nomenclature", equipement.getId()).with(role(role)));
    }

    private ResultActions ajouter(String role, Equipement equipement, long pieceId, String quantite) throws Exception {
        return mvc.perform(post("/api/equipements/{id}/nomenclature", equipement.getId()).with(role(role))
                .contentType(MediaType.APPLICATION_JSON).content(corps(pieceId, quantite)));
    }

    private ResultActions retirer(String role, Equipement equipement, Long ligneId) throws Exception {
        return mvc.perform(delete("/api/equipements/{id}/nomenclature/{ligneId}", equipement.getId(), ligneId)
                .with(role(role)));
    }

    private static String corps(long pieceId, String quantite) {
        return "{\"pieceId\": %d, \"quantiteMontee\": %s}".formatted(pieceId, quantite);
    }

    private static ResultActions erreur(ResultActions reponse, int statut, String code) throws Exception {
        return reponse.andExpect(status().is(statut))
                .andExpect(jsonPath("$.status").value(statut))
                .andExpect(jsonPath("$.code").value(code));
    }
}
