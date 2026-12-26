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
import jakarta.persistence.OneToOne;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Décision du magasinier sur une pièce dormante : qui, quand et pourquoi. Jamais modifiée ni supprimée. */
@Entity
@Immutable
public class DecisionDormance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Piece piece;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private TypeDecision decision;

    private String motif;

    /** Identifiant Keycloak de l'auteur (claim sub du jeton). */
    private String auteurId;

    @Column(name = "date_decision")
    private Instant date;

    /** Mouvement créé par un retour fournisseur ou une mise au rebut ; vide pour les autres décisions. */
    @OneToOne(fetch = FetchType.LAZY)
    private Mouvement mouvement;

    protected DecisionDormance() {
        // Exigé par JPA
    }

    public DecisionDormance(Piece piece, TypeDecision decision, String motif, String auteurId, Instant date,
                            Mouvement mouvement) {
        this.piece = piece;
        this.decision = decision;
        this.motif = motif;
        this.auteurId = auteurId;
        this.date = date;
        this.mouvement = mouvement;
    }

    public Long getId() {
        return id;
    }

    public Piece getPiece() {
        return piece;
    }

    public TypeDecision getDecision() {
        return decision;
    }

    public String getMotif() {
        return motif;
    }

    public String getAuteurId() {
        return auteurId;
    }

    public Instant getDate() {
        return date;
    }

    public Mouvement getMouvement() {
        return mouvement;
    }
}
