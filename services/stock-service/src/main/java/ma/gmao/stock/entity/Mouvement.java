package ma.gmao.stock.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Mouvement du stock physique d'une pièce : quoi, combien, qui et quand. Jamais modifié ni supprimé. */
@Entity
@Immutable
public class Mouvement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Piece piece;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private TypeMouvement type;

    /** Toujours positive. */
    private int quantite;

    /** Effet signé sur le stock physique. */
    private int variation;

    private int quantitePhysiqueApres;

    /** OT concerné (Maintenance Service), pour une sortie ou un retour. */
    private Long otId;

    /** Commande reçue (Achat Service), pour une entrée. */
    private Long commandeId;

    private String motif;

    /** Identifiant Keycloak de l'auteur (claim sub du jeton) ; vide si l'application agit seule. */
    private String utilisateurId;

    @Column(name = "date_mouvement")
    private Instant date;

    protected Mouvement() {
        // Exigé par JPA
    }

    /** À créer après la mise à jour du stock de la pièce : la quantité obtenue y est lue. */
    public Mouvement(Piece piece, TypeMouvement type, int variation, Long otId, String motif, String utilisateurId,
                     Instant date) {
        this(piece, type, variation, otId, null, motif, utilisateurId, date);
    }

    /** Entrée : commandeId est la commande reçue (Achat Service). */
    public Mouvement(Piece piece, TypeMouvement type, int variation, Long otId, Long commandeId, String motif,
                     String utilisateurId, Instant date) {
        this.piece = piece;
        this.type = type;
        this.quantite = Math.abs(variation);
        this.variation = variation;
        this.quantitePhysiqueApres = piece.getStock().getQuantitePhysique();
        this.otId = otId;
        this.commandeId = commandeId;
        this.motif = motif;
        this.utilisateurId = utilisateurId;
        this.date = date;
    }

    public Long getId() {
        return id;
    }

    public Piece getPiece() {
        return piece;
    }

    public TypeMouvement getType() {
        return type;
    }

    public int getQuantite() {
        return quantite;
    }

    public int getVariation() {
        return variation;
    }

    public int getQuantitePhysiqueApres() {
        return quantitePhysiqueApres;
    }

    public Long getOtId() {
        return otId;
    }

    public Long getCommandeId() {
        return commandeId;
    }

    public String getMotif() {
        return motif;
    }

    public String getUtilisateurId() {
        return utilisateurId;
    }

    public Instant getDate() {
        return date;
    }
}
