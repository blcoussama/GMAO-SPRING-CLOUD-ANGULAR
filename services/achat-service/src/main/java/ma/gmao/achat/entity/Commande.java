package ma.gmao.achat.entity;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Version;
import ma.gmao.achat.exception.MetierException;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Commande envoyée à un fournisseur : une ligne par demande d'achat validée. */
@Entity
public class Commande {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long fournisseurId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private StatutCommande statut;

    private Instant dateCommande;

    private String auteurId;

    /** Connue après la confirmation du fournisseur. */
    private LocalDate dateLivraisonPrevue;

    private String motifAnnulation;

    private String annulateurId;

    private Instant dateAnnulation;

    /** Le magasinier a été prévenu du retard. */
    private boolean retardSignale;

    @OneToMany(mappedBy = "commande", cascade = CascadeType.ALL)
    @OrderBy("id")
    @BatchSize(size = 50)
    private List<LigneCommande> lignes = new ArrayList<>();

    @OneToMany(mappedBy = "commande", cascade = CascadeType.ALL)
    @OrderBy("id")
    @BatchSize(size = 50)
    private List<Reception> receptions = new ArrayList<>();

    @Version
    private long version;

    protected Commande() {
        // Exigé par JPA
    }

    public Commande(Long fournisseurId, String auteurId, Instant date) {
        this.fournisseurId = fournisseurId;
        this.auteurId = auteurId;
        this.dateCommande = date;
        this.statut = StatutCommande.ENVOYEE;
    }

    /** À appeler une fois la commande enregistrée : la demande garde son identifiant. */
    public void ajouter(DemandeAchat demande) {
        lignes.add(new LigneCommande(this, demande));
        demande.commander(id);
    }

    /** Renvoie faux si la commande n'attend plus de confirmation : la réponse du fournisseur est alors ignorée. */
    public boolean confirmer(LocalDate dateLivraison) {
        if (statut != StatutCommande.ENVOYEE) {
            return false;
        }
        this.statut = StatutCommande.CONFIRMEE;
        this.dateLivraisonPrevue = dateLivraison;
        return true;
    }

    /** Toutes les quantités sont contrôlées avant d'en enregistrer une seule. */
    public Reception recevoir(Map<Long, Integer> quantites, String auteurId, Instant date) {
        if (statut != StatutCommande.CONFIRMEE && statut != StatutCommande.PARTIELLEMENT_RECUE) {
            throw MetierException.commandeNonReceptionnable(statut);
        }
        quantites.forEach((pieceId, quantite) -> {
            int attendue = ligne(pieceId).getQuantiteAttendue();
            if (quantite > attendue) {
                throw MetierException.quantiteRecueExcessive(attendue, quantite);
            }
        });
        quantites.forEach((pieceId, quantite) -> ligne(pieceId).recevoir(quantite));
        boolean toutRecu = lignes.stream().allMatch(ligne -> ligne.getQuantiteAttendue() == 0);
        this.statut = toutRecu ? StatutCommande.RECUE : StatutCommande.PARTIELLEMENT_RECUE;
        Reception reception = new Reception(this, quantites, auteurId, date);
        receptions.add(reception);
        return reception;
    }

    public void annuler(String motif, String utilisateurId, Instant date) {
        if (statut == StatutCommande.RECUE || statut == StatutCommande.ANNULEE) {
            throw MetierException.commandeNonAnnulable(statut);
        }
        this.statut = StatutCommande.ANNULEE;
        this.motifAnnulation = motif;
        this.annulateurId = utilisateurId;
        this.dateAnnulation = date;
    }

    public LigneCommande ligne(Long pieceId) {
        return lignes.stream().filter(ligne -> ligne.getPieceId().equals(pieceId)).findFirst()
                .orElseThrow(() -> MetierException.pieceHorsCommande(pieceId));
    }

    /** Date de livraison dépassée, et tout n'est pas reçu. */
    public boolean estEnRetard(LocalDate aujourdHui) {
        return dateLivraisonPrevue != null && dateLivraisonPrevue.isBefore(aujourdHui)
                && statut != StatutCommande.RECUE && statut != StatutCommande.ANNULEE;
    }

    /** Renvoie faux si le retard était déjà signalé. */
    public boolean signalerRetard() {
        boolean nouveau = !retardSignale;
        this.retardSignale = true;
        return nouveau;
    }

    /** Numéro affiché, par exemple CMD-0042. */
    public String getNumero() {
        return "CMD-%04d".formatted(id);
    }

    public Long getId() {
        return id;
    }

    public Long getFournisseurId() {
        return fournisseurId;
    }

    public StatutCommande getStatut() {
        return statut;
    }

    public Instant getDateCommande() {
        return dateCommande;
    }

    public LocalDate getDateLivraisonPrevue() {
        return dateLivraisonPrevue;
    }

    public String getMotifAnnulation() {
        return motifAnnulation;
    }

    public List<LigneCommande> getLignes() {
        return List.copyOf(lignes);
    }

    public List<Reception> getReceptions() {
        return List.copyOf(receptions);
    }
}
