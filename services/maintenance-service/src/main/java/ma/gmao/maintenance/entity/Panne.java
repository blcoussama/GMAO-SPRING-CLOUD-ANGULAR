package ma.gmao.maintenance.entity;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Panne signalée sur un équipement : quoi, qui et quand. */
@Entity
public class Panne {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Équipement (Equipement Service). */
    private Long equipementId;

    private String description;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private Gravite gravite;

    private boolean avecArret;

    private Instant dateDeclaration;

    /** Identifiant Keycloak de l'utilisateur (claim sub du jeton). */
    private String declarantId;

    protected Panne() {
        // Exigé par JPA
    }

    public Panne(Long equipementId, String description, Gravite gravite, boolean avecArret, Instant dateDeclaration,
                 String declarantId) {
        this.equipementId = equipementId;
        this.description = description;
        this.gravite = gravite;
        this.avecArret = avecArret;
        this.dateDeclaration = dateDeclaration;
        this.declarantId = declarantId;
    }

    public Long getId() {
        return id;
    }

    public Long getEquipementId() {
        return equipementId;
    }

    public String getDescription() {
        return description;
    }

    public Gravite getGravite() {
        return gravite;
    }

    public boolean isAvecArret() {
        return avecArret;
    }

    public Instant getDateDeclaration() {
        return dateDeclaration;
    }

    public String getDeclarantId() {
        return declarantId;
    }
}
