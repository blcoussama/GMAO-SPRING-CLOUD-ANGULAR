package ma.gmao.achat.entity;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Version;
import ma.gmao.achat.exception.MetierException;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Demande d'achat d'une pièce, créée par une alerte ou à la main ; une seule est ouverte par pièce. */
@Entity
public class DemandeAchat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Pièce (Stock Service). */
    private Long pieceId;

    /** Vaut pieceId tant que la demande est ouverte, puis null : la base refuse deux demandes ouvertes. */
    private Long pieceOuverteId;

    private Long fournisseurId;

    /** OT bloqué à l'origine d'une demande urgente (Maintenance Service). */
    private Long otId;

    private int quantite;

    private BigDecimal prixUnitaire;

    private int delaiApproJours;

    private boolean urgente;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private OrigineDA origine;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private StatutDA statut;

    private String motifRejet;

    private Instant dateCreation;

    /** Identifiant Keycloak ; vide pour une demande créée par une alerte. */
    private String auteurId;

    private String decideurId;

    private Instant dateDecision;

    private Long commandeId;

    @Version
    private long version;

    protected DemandeAchat() {
        // Exigé par JPA
    }

    private DemandeAchat(OrigineDA origine, Long pieceId, Long fournisseurId, int quantite, BigDecimal prixUnitaire,
                         int delaiApproJours, String auteurId, Instant date) {
        this.origine = origine;
        this.pieceId = pieceId;
        this.pieceOuverteId = pieceId;
        this.fournisseurId = fournisseurId;
        this.quantite = quantite;
        this.prixUnitaire = prixUnitaire;
        this.delaiApproJours = delaiApproJours;
        this.auteurId = auteurId;
        this.dateCreation = date;
        this.statut = StatutDA.CREEE;
    }

    public static DemandeAchat manuelle(Long pieceId, Long fournisseurId, int quantite, BigDecimal prixUnitaire,
                                        int delaiApproJours, String auteurId, Instant date) {
        return new DemandeAchat(OrigineDA.MANUELLE, pieceId, fournisseurId, quantite, prixUnitaire, delaiApproJours,
                auteurId, date);
    }

    /** otBloque : null pour une alerte ordinaire. */
    public static DemandeAchat depuisAlerte(Long pieceId, Long fournisseurId, int quantite, BigDecimal prixUnitaire,
                                            int delaiApproJours, Long otBloque, Instant date) {
        DemandeAchat demande = new DemandeAchat(OrigineDA.ALERTE, pieceId, fournisseurId, quantite, prixUnitaire,
                delaiApproJours, null, date);
        demande.urgente = otBloque != null;
        demande.otId = otBloque;
        return demande;
    }

    /** Nouvelle alerte sur une demande déjà ouverte ; renvoie vrai si elle devient urgente. */
    public boolean completer(int supplement, Long otBloque) {
        this.quantite += supplement;
        if (otBloque == null || urgente) {
            return false;
        }
        this.urgente = true;
        this.otId = otBloque;
        return true;
    }

    public void modifierQuantite(int quantite) {
        if (!estOuverte()) {
            throw MetierException.statutDemandeIncompatible(statut);
        }
        this.quantite = quantite;
    }

    public void valider(String decideurId, Instant date) {
        decider(StatutDA.VALIDEE, decideurId, date);
    }

    public void rejeter(String motif, String decideurId, Instant date) {
        decider(StatutDA.REJETEE, decideurId, date);
        this.motifRejet = motif;
        this.pieceOuverteId = null;
    }

    private void decider(StatutDA decision, String decideurId, Instant date) {
        if (statut != StatutDA.CREEE) {
            throw MetierException.statutDemandeIncompatible(statut);
        }
        this.statut = decision;
        this.decideurId = decideurId;
        this.dateDecision = date;
    }

    void commander(Long commandeId) {
        this.statut = StatutDA.COMMANDEE;
        this.commandeId = commandeId;
        this.pieceOuverteId = null;
    }

    public boolean estOuverte() {
        return statut == StatutDA.CREEE || statut == StatutDA.VALIDEE;
    }

    public Long getId() {
        return id;
    }

    public Long getPieceId() {
        return pieceId;
    }

    public Long getFournisseurId() {
        return fournisseurId;
    }

    public Long getOtId() {
        return otId;
    }

    public int getQuantite() {
        return quantite;
    }

    public BigDecimal getPrixUnitaire() {
        return prixUnitaire;
    }

    public int getDelaiApproJours() {
        return delaiApproJours;
    }

    public boolean isUrgente() {
        return urgente;
    }

    public OrigineDA getOrigine() {
        return origine;
    }

    public StatutDA getStatut() {
        return statut;
    }

    public String getMotifRejet() {
        return motifRejet;
    }

    public Instant getDateCreation() {
        return dateCreation;
    }

    public String getDecideurId() {
        return decideurId;
    }

    public Instant getDateDecision() {
        return dateDecision;
    }

    public Long getCommandeId() {
        return commandeId;
    }
}
