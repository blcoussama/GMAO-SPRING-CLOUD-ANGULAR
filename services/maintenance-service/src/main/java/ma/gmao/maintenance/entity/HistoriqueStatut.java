package ma.gmao.maintenance.entity;

import java.time.Instant;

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

/** Période passée par un OT dans un statut, avec l'auteur du changement. */
@Entity
public class HistoriqueStatut {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private OrdreTravail ordreTravail;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private StatutOT statut;

    private Instant dateDebut;

    /** Vide pour le statut actuel. */
    private Instant dateFin;

    /** Identifiant Keycloak ; vide si l'application a changé le statut seule. */
    private String utilisateurId;

    private String commentaire;

    /** Attente de pièce trop longue déjà signalée au responsable. */
    private boolean rappelEnvoye;

    protected HistoriqueStatut() {
        // Exigé par JPA
    }

    HistoriqueStatut(OrdreTravail ordreTravail, StatutOT statut, Instant dateDebut, String utilisateurId,
                     String commentaire) {
        this.ordreTravail = ordreTravail;
        this.statut = statut;
        this.dateDebut = dateDebut;
        this.utilisateurId = utilisateurId;
        this.commentaire = commentaire;
    }

    void terminer(Instant date) {
        this.dateFin = date;
    }

    public void marquerRappelEnvoye() {
        this.rappelEnvoye = true;
    }

    public OrdreTravail getOrdreTravail() {
        return ordreTravail;
    }

    public StatutOT getStatut() {
        return statut;
    }

    public Instant getDateDebut() {
        return dateDebut;
    }

    public Instant getDateFin() {
        return dateFin;
    }

    public String getUtilisateurId() {
        return utilisateurId;
    }

    public String getCommentaire() {
        return commentaire;
    }
}
