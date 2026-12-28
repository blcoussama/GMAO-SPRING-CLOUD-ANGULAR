package ma.gmao.maintenance.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Pièce demandée pour un OT ; les quantités réservées et sorties se lisent dans le Stock Service. */
@Entity
public class BesoinPiece {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private OrdreTravail ordreTravail;

    /** Pièce (Stock Service). */
    private Long pieceId;

    private int quantite;

    /** Commun aux lignes d'une même demande, et réutilisé à chaque nouvel envoi. */
    private UUID demandeId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private EtatEnvoi etatEnvoi;

    private Instant dateDemande;

    protected BesoinPiece() {
        // Exigé par JPA
    }

    BesoinPiece(OrdreTravail ordreTravail, Long pieceId, int quantite, UUID demandeId, Instant dateDemande) {
        this.ordreTravail = ordreTravail;
        this.pieceId = pieceId;
        this.quantite = quantite;
        this.demandeId = demandeId;
        this.etatEnvoi = EtatEnvoi.EN_ATTENTE_ENVOI;
        this.dateDemande = dateDemande;
    }

    void marquerEnvoye() {
        this.etatEnvoi = EtatEnvoi.ENVOYEE;
    }

    public Long getId() {
        return id;
    }

    public OrdreTravail getOrdreTravail() {
        return ordreTravail;
    }

    public Long getPieceId() {
        return pieceId;
    }

    public int getQuantite() {
        return quantite;
    }

    public UUID getDemandeId() {
        return demandeId;
    }

    public EtatEnvoi getEtatEnvoi() {
        return etatEnvoi;
    }

    public Instant getDateDemande() {
        return dateDemande;
    }
}
