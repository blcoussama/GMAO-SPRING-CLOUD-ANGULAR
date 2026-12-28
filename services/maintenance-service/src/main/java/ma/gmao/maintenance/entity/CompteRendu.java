package ma.gmao.maintenance.entity;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToOne;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Compte rendu d'une intervention, validé ou renvoyé par le responsable. */
@Entity
public class CompteRendu {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    private OrdreTravail ordreTravail;

    private String cause;

    private String actions;

    private Instant dateSaisie;

    /** Identifiant Keycloak de l'auteur. */
    private String auteurId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private StatutCompteRendu statut;

    private String commentaireRenvoi;

    protected CompteRendu() {
        // Exigé par JPA
    }

    CompteRendu(OrdreTravail ordreTravail) {
        this.ordreTravail = ordreTravail;
    }

    /** Une correction remet le compte rendu à valider. */
    void saisir(String cause, String actions, String auteurId, Instant date) {
        this.cause = cause;
        this.actions = actions;
        this.auteurId = auteurId;
        this.dateSaisie = date;
        this.statut = StatutCompteRendu.A_VALIDER;
        this.commentaireRenvoi = null;
    }

    void valider() {
        this.statut = StatutCompteRendu.VALIDE;
    }

    void renvoyer(String commentaire) {
        this.statut = StatutCompteRendu.RENVOYE;
        this.commentaireRenvoi = commentaire;
    }

    public Long getId() {
        return id;
    }

    public String getCause() {
        return cause;
    }

    public String getActions() {
        return actions;
    }

    public Instant getDateSaisie() {
        return dateSaisie;
    }

    public String getAuteurId() {
        return auteurId;
    }

    public StatutCompteRendu getStatut() {
        return statut;
    }

    public String getCommentaireRenvoi() {
        return commentaireRenvoi;
    }
}
