package ma.gmao.achat.entity;

import java.math.BigDecimal;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

/** Pièce commandée, issue d'une demande d'achat. */
@Entity
public class LigneCommande {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Commande commande;

    private Long pieceId;

    private int quantite;

    private int quantiteRecue;

    private BigDecimal prixUnitaire;

    private int delaiApproJours;

    private Long demandeAchatId;

    protected LigneCommande() {
        // Exigé par JPA
    }

    LigneCommande(Commande commande, DemandeAchat demande) {
        this.commande = commande;
        this.pieceId = demande.getPieceId();
        this.quantite = demande.getQuantite();
        this.prixUnitaire = demande.getPrixUnitaire();
        this.delaiApproJours = demande.getDelaiApproJours();
        this.demandeAchatId = demande.getId();
    }

    void recevoir(int quantite) {
        this.quantiteRecue += quantite;
    }

    public int getQuantiteAttendue() {
        return quantite - quantiteRecue;
    }

    public Long getPieceId() {
        return pieceId;
    }

    public int getQuantite() {
        return quantite;
    }

    public int getQuantiteRecue() {
        return quantiteRecue;
    }

    public BigDecimal getPrixUnitaire() {
        return prixUnitaire;
    }

    public int getDelaiApproJours() {
        return delaiApproJours;
    }

    public Long getDemandeAchatId() {
        return demandeAchatId;
    }
}
