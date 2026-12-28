package ma.gmao.maintenance.entity;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

/** Technicien affecté à un OT. */
@Entity
public class Affectation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private OrdreTravail ordreTravail;

    /** Identifiant Keycloak du technicien. */
    private String technicienId;

    private Instant dateAffectation;

    protected Affectation() {
        // Exigé par JPA
    }

    Affectation(OrdreTravail ordreTravail, String technicienId, Instant dateAffectation) {
        this.ordreTravail = ordreTravail;
        this.technicienId = technicienId;
        this.dateAffectation = dateAffectation;
    }

    public String getTechnicienId() {
        return technicienId;
    }

    public Instant getDateAffectation() {
        return dateAffectation;
    }
}
