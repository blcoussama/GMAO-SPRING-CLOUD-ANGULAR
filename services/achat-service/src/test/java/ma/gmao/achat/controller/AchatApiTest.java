package ma.gmao.achat.controller;

import static ma.gmao.achat.controller.Jetons.role;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import com.jayway.jsonpath.JsonPath;
import ma.gmao.achat.entity.Fournisseur;
import ma.gmao.achat.messaging.AlerteConsommateur;
import ma.gmao.achat.messaging.CommandeFournisseur.Confirmation;
import ma.gmao.achat.messaging.CommandeFournisseur.Envoi;
import ma.gmao.achat.messaging.EchangesFournisseur;
import ma.gmao.achat.messaging.EvenementsAchat.CommandeAnnulee;
import ma.gmao.achat.messaging.EvenementsAchat.CommandeEnvoyee;
import ma.gmao.achat.messaging.EvenementsAchat.DemandeAchatModifiee;
import ma.gmao.achat.messaging.EvenementsAchat.DemandeAchatOuverte;
import ma.gmao.achat.messaging.EvenementsAchat.DemandeAchatRejetee;
import ma.gmao.achat.messaging.EvenementsAchat.ReceptionEnregistree;
import ma.gmao.achat.messaging.Notifications;
import ma.gmao.achat.messaging.PublicationEvenements.Fait;
import ma.gmao.achat.repository.FournisseurRepository;
import ma.gmao.achat.service.CommandeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/** De l'alerte à la réception, avec les événements publiés ; chaque test est annulé à la fin. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@RecordApplicationEvents
class AchatApiTest {

    private static final long ROULEMENT = 12;
    private static final long JOINT = 15;

    @Autowired
    private MockMvc mvc;
    @Autowired
    private FournisseurRepository fournisseurs;
    @Autowired
    private AlerteConsommateur alertes;
    @Autowired
    private EchangesFournisseur echanges;
    @Autowired
    private CommandeService commandes;
    @Autowired
    private ApplicationEvents evenements;

    private Long fournisseur;

    @BeforeEach
    void preparer() {
        fournisseur = fournisseurs.save(new Fournisseur("Roulements du Nord", "contact@exemple.ma", 3)).getId();
    }

    @Test
    void alerteUrgente_creeUneDemandeEnTeteDeListe() throws Exception {
        alerter(JOINT, 5, 0, null);
        alerter(ROULEMENT, 4, 0, 153L);

        lister("MAGASINIER").andExpect(jsonPath("$.content[*].pieceId", contains((int) ROULEMENT, (int) JOINT)))
                .andExpect(jsonPath("$.content[0].urgente").value(true))
                .andExpect(jsonPath("$.content[0].otId").value(153))
                .andExpect(jsonPath("$.content[0].origine").value("ALERTE"))
                .andExpect(jsonPath("$.content[0].quantite").value(4))
                .andExpect(jsonPath("$.content[1].urgente").value(false));
        assertThat(publies(DemandeAchatOuverte.class)).hasSize(2);
    }

    /** Le stock a déjà compté la première demande : la nouvelle alerte ne demande que le complément. */
    @Test
    void nouvelleAlerte_completeLaDemandeOuverte() throws Exception {
        alerter(ROULEMENT, 4, 0, null);
        alerter(ROULEMENT, 2, 4, 153L);
        lister("MAGASINIER").andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].quantite").value(6))
                .andExpect(jsonPath("$.content[0].urgente").value(true));
        DemandeAchatModifiee modifiee = seul(DemandeAchatModifiee.class);
        assertThat(modifiee.ancienneQuantite()).isEqualTo(4);
        assertThat(modifiee.nouvelleQuantite()).isEqualTo(6);
    }

    /** Deux alertes parties avant que le stock connaisse la première demande : rien n'est acheté deux fois. */
    @Test
    void alerteCalculeeAvantLaDemandeOuverte_nAchetePasDeuxFois() throws Exception {
        alerter(ROULEMENT, 4, 0, null);
        alerter(ROULEMENT, 5, 0, null);
        lister("MAGASINIER").andExpect(jsonPath("$.content[0].quantite").value(5));
    }

    @Test
    void demandeManuelle_estUniqueParPiece() throws Exception {
        int id = creer(ROULEMENT, fournisseur, 3);
        erreur(action(post("/api/demandes-achat"), demande(ROULEMENT, fournisseur, 1)), 409,
                "DEMANDE_ACHAT_DEJA_OUVERTE").andExpect(jsonPath("$.details.demandeAchatId").value(id));
        erreur(action(post("/api/demandes-achat"), demande(JOINT, 999_999L, 1)), 404, "FOURNISSEUR_INTROUVABLE");
        rejeter(id, "\"Trop cher\"");
        creer(ROULEMENT, fournisseur, 2);
    }

    @Test
    void decision_valideModifieOuRejette() throws Exception {
        int id = creer(ROULEMENT, fournisseur, 3);
        erreur(decider(id, "{\"action\": \"MODIFIER\"}"), 400, "QUANTITE_OBLIGATOIRE");
        erreur(rejeter(id, "\" \""), 400, "MOTIF_OBLIGATOIRE");
        decider(id, "{\"action\": \"VALIDER\", \"quantite\": 5}").andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("VALIDEE"))
                .andExpect(jsonPath("$.quantite").value(5))
                .andExpect(jsonPath("$.decideurId").value("sub-MAGASINIER"));
        erreur(rejeter(id, "\"Trop tard\""), 409, "STATUT_DEMANDE_INCOMPATIBLE");
        assertThat(seul(DemandeAchatModifiee.class).nouvelleQuantite()).isEqualTo(5);

        int autre = creer(JOINT, fournisseur, 3);
        rejeter(autre, "\"Trop cher\"").andExpect(jsonPath("$.statut").value("REJETEE"));
        assertThat(seul(DemandeAchatRejetee.class).quantite()).isEqualTo(3);
    }

    @Test
    void commande_deLEnvoiALaReceptionTotale() throws Exception {
        int commande = commander(validee(ROULEMENT, 4), validee(JOINT, 2));
        lire(commande).andExpect(jsonPath("$.statut").value("ENVOYEE"))
                .andExpect(jsonPath("$.numero").value("CMD-%04d".formatted(commande)))
                .andExpect(jsonPath("$.lignes", hasSize(2)));
        assertThat(publies(CommandeEnvoyee.class)).hasSize(2);
        assertThat(evenements.stream(Envoi.class)).singleElement()
                .satisfies(envoi -> assertThat(envoi.lignes().getFirst().delaiApproJours()).isEqualTo(2));

        erreur(recevoir(commande, ligne(ROULEMENT, 1)), 409, "COMMANDE_NON_RECEPTIONNABLE");
        confirmer(commande, LocalDate.now().plusDays(2));
        erreur(recevoir(commande, ligne(ROULEMENT, 5)), 409, "QUANTITE_RECUE_EXCESSIVE");
        erreur(recevoir(commande, ligne(99, 1)), 409, "PIECE_HORS_COMMANDE");
        recevoir(commande, ligne(ROULEMENT, 1)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.statut").value("PARTIELLEMENT_RECUE"));
        assertThat(seul(ReceptionEnregistree.class).quantiteRestante()).isEqualTo(3);
        recevoir(commande, ligne(ROULEMENT, 3), ligne(JOINT, 2))
                .andExpect(jsonPath("$.statut").value("RECUE"))
                .andExpect(jsonPath("$.receptions", hasSize(2)));
        erreur(action(post("/api/commandes/{id}/annulation", commande), "{}"), 409, "COMMANDE_NON_ANNULABLE");
    }

    @Test
    void annulation_publieCeQuiNEstPasRecu() throws Exception {
        int commande = commander(validee(ROULEMENT, 4));
        confirmer(commande, LocalDate.now());
        recevoir(commande, ligne(ROULEMENT, 1));
        mvc.perform(post("/api/commandes/{id}/annulation", commande).with(role("MAGASINIER")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.statut").value("ANNULEE"));
        assertThat(seul(CommandeAnnulee.class).quantiteNonRecue()).isEqualTo(3);
        // Une confirmation tardive est ignorée
        confirmer(commande, LocalDate.now());
        lire(commande).andExpect(jsonPath("$.statut").value("ANNULEE"));
    }

    @Test
    void commande_exigeDesDemandesValideesDUnSeulFournisseur() throws Exception {
        erreur(action(post("/api/commandes"), ids(creer(ROULEMENT, fournisseur, 1))), 409,
                "STATUT_DEMANDE_INCOMPATIBLE");
        Long autre = fournisseurs.save(new Fournisseur("Joints du Sud", "joints@exemple.ma", 5)).getId();
        int id = creer(JOINT, autre, 1);
        decider(id, "{\"action\": \"VALIDER\"}");
        erreur(action(post("/api/commandes"), ids(validee(40, 1), id)), 409, "FOURNISSEURS_DIFFERENTS");
        erreur(action(post("/api/commandes"), ids(999_999)), 404, "DEMANDE_ACHAT_INTROUVABLE");
    }

    @Test
    void retard_estSignaleQuandLaDateEstDepassee() throws Exception {
        int enRetard = commander(validee(ROULEMENT, 4));
        confirmer(enRetard, LocalDate.now().minusDays(2));
        int aLHeure = commander(validee(JOINT, 4));
        confirmer(aLHeure, LocalDate.now().plusDays(2));
        mvc.perform(get("/api/commandes").with(role("RESP_MAINTENANCE")).param("enRetard", "true"))
                .andExpect(jsonPath("$.content[*].id", contains(enRetard)))
                .andExpect(jsonPath("$.content[0].enRetard").value(true));
        mvc.perform(get("/api/commandes").with(role("ADMIN")).param("enRetard", "false"))
                .andExpect(jsonPath("$.content[*].id", contains(aLHeure)));
    }

    @Test
    void fournisseurs_seCreentSeModifientEtSeCherchent() throws Exception {
        action(post("/api/fournisseurs"),
                "{\"raisonSociale\": \"Joints du Sud\", \"email\": \"j@exemple.ma\", \"delaiMoyen\": 5}")
                .andExpect(status().isCreated());
        erreur(action(post("/api/fournisseurs"),
                "{\"raisonSociale\": \"X\", \"email\": \"invalide\", \"delaiMoyen\": -1}"), 400, "VALIDATION_ECHOUEE")
                .andExpect(jsonPath("$.details.email").exists())
                .andExpect(jsonPath("$.details.delaiMoyen").exists());
        action(put("/api/fournisseurs/{id}", fournisseur),
                "{\"raisonSociale\": \"Roulements du Nord\", \"email\": \"r@exemple.ma\", \"delaiMoyen\": 7}")
                .andExpect(jsonPath("$.delaiMoyen").value(7));
        mvc.perform(get("/api/fournisseurs").with(role("MAGASINIER")).param("recherche", "NORD"))
                .andExpect(jsonPath("$.content[*].id", contains(fournisseur.intValue())));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/demandes-achat", "/api/commandes", "/api/fournisseurs"})
    void droits_technicienExclu_responsableEnLecture(String chemin) throws Exception {
        erreur(mvc.perform(get(chemin).with(role("TECHNICIEN"))), 403, "ACCES_REFUSE");
        mvc.perform(get(chemin).with(role("RESP_MAINTENANCE"))).andExpect(status().isOk());
        mvc.perform(get(chemin)).andExpect(status().isUnauthorized());
        String corps = switch (chemin) {
            case "/api/commandes" -> ids(1);
            case "/api/fournisseurs" -> "{\"raisonSociale\": \"X\", \"email\": \"x@exemple.ma\", \"delaiMoyen\": 1}";
            default -> demande(ROULEMENT, fournisseur, 1);
        };
        erreur(mvc.perform(post(chemin).with(role("RESP_MAINTENANCE"))
                .contentType(MediaType.APPLICATION_JSON).content(corps)), 403, "ACCES_REFUSE");
    }

    @Test
    void magasinier_estPrevenuDesDemandesEtUneSeuleFoisDUnRetard() throws Exception {
        alerter(JOINT, 5, 0, null);
        alerter(JOINT, 1, 5, 153L);
        assertThat(evenements.stream(Notifications.Envoi.class)
                .map(envoi -> envoi.cle() + " " + envoi.message().urgente()))
                .containsExactly("magasin.demande-achat-creee false", "magasin.demande-achat-creee true");

        confirmer(commander(validee(ROULEMENT, 4)), LocalDate.now().minusDays(2));
        commandes.signalerRetards();
        commandes.signalerRetards();
        assertThat(evenements.stream(Notifications.Envoi.class).map(Notifications.Envoi::cle)
                .filter("magasin.commande-en-retard"::equals)).hasSize(1);
    }

    private void alerter(long pieceId, int proposee, int enCommande, Long otId) {
        alertes.recevoir("""
                {"eventId": "%s", "type": "AlerteReappro", "occurredAt": "2026-12-14T09:15:01Z",
                 "source": "stock-service", "payload": {"pieceId": %d, "fournisseurId": %d, "prixUnitaire": 80.0,
                 "delaiApproJours": 2, "quantiteProposee": %d, "urgente": %b, "otId": %s, "quantiteDisponible": 0,
                 "quantiteEnCommande": %d, "quantiteManquante": 0, "stockMin": 0, "stockMax": 4}}
                """.formatted(UUID.randomUUID(), pieceId, fournisseur, proposee, otId != null, otId, enCommande));
    }

    private void confirmer(int commande, LocalDate livraison) {
        echanges.confirmer(new Confirmation(UUID.randomUUID(), Instant.now(), (long) commande, "CMD", livraison));
    }

    private int creer(long pieceId, Long fournisseurId, int quantite) throws Exception {
        return id(action(post("/api/demandes-achat"), demande(pieceId, fournisseurId, quantite))
                .andExpect(status().isCreated()));
    }

    private int validee(long pieceId, int quantite) throws Exception {
        int id = creer(pieceId, fournisseur, quantite);
        decider(id, "{\"action\": \"VALIDER\"}").andExpect(status().isOk());
        return id;
    }

    private int commander(int... demandes) throws Exception {
        return id(action(post("/api/commandes"), ids(demandes)).andExpect(status().isCreated()));
    }

    private static int id(ResultActions reponse) throws Exception {
        return JsonPath.read(reponse.andReturn().getResponse().getContentAsString(), "$.id");
    }

    private static String ids(int... demandes) {
        return "{\"demandeAchatIds\": %s}".formatted(Arrays.toString(demandes));
    }

    private static String demande(long pieceId, Long fournisseurId, int quantite) {
        return """
                {"pieceId": %d, "fournisseurId": %d, "quantite": %d, "prixUnitaire": 80.50, "delaiApproJours": 2}
                """.formatted(pieceId, fournisseurId, quantite);
    }

    private static String ligne(long pieceId, int quantite) {
        return "{\"pieceId\": %d, \"quantiteRecue\": %d}".formatted(pieceId, quantite);
    }

    private ResultActions recevoir(int commande, String... lignes) throws Exception {
        return action(post("/api/commandes/{id}/receptions", commande),
                "{\"lignes\": [%s]}".formatted(String.join(",", lignes)));
    }

    private ResultActions decider(int id, String corps) throws Exception {
        return action(patch("/api/demandes-achat/{id}", id), corps);
    }

    private ResultActions rejeter(int id, String motif) throws Exception {
        return decider(id, "{\"action\": \"REJETER\", \"motifRejet\": %s}".formatted(motif));
    }

    private ResultActions lire(int commande) throws Exception {
        return mvc.perform(get("/api/commandes/{id}", commande).with(role("MAGASINIER")));
    }

    private ResultActions lister(String role) throws Exception {
        return mvc.perform(get("/api/demandes-achat").with(role(role)));
    }

    private ResultActions action(MockHttpServletRequestBuilder requete, String corps) throws Exception {
        return mvc.perform(requete.with(role("MAGASINIER")).contentType(MediaType.APPLICATION_JSON).content(corps));
    }

    private static ResultActions erreur(ResultActions reponse, int statut, String code) throws Exception {
        return reponse.andExpect(status().is(statut)).andExpect(jsonPath("$.code").value(code));
    }

    private <T> List<T> publies(Class<T> type) {
        return evenements.stream(Fait.class).map(Fait::contenu).filter(type::isInstance).map(type::cast).toList();
    }

    private <T> T seul(Class<T> type) {
        assertThat(publies(type)).hasSize(1);
        return publies(type).getFirst();
    }
}
