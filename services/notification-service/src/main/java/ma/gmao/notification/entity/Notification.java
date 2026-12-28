package ma.gmao.notification.entity;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Message affiché à un utilisateur, et envoyé aussi par e-mail s'il est urgent. */
@Entity
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Identifiant Keycloak. */
    private String destinataireId;

    /** Rôle visé par la demande, s'il y en avait un. */
    private String role;

    private String type;

    private String message;

    private boolean urgente;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private Canal canal;

    private Instant dateEnvoi;

    private boolean lu;

    protected Notification() {
        // Exigé par JPA
    }

    public Notification(String destinataireId, String role, String type, String message, boolean urgente,
                        Instant dateEnvoi) {
        this.destinataireId = destinataireId;
        this.role = role;
        this.type = type;
        this.message = message;
        this.urgente = urgente;
        this.canal = urgente ? Canal.EMAIL : Canal.IN_APP;
        this.dateEnvoi = dateEnvoi;
    }

    public void marquerLue() {
        this.lu = true;
    }

    public Long getId() {
        return id;
    }

    public String getDestinataireId() {
        return destinataireId;
    }

    public String getRole() {
        return role;
    }

    public String getType() {
        return type;
    }

    public String getMessage() {
        return message;
    }

    public boolean isUrgente() {
        return urgente;
    }

    public Canal getCanal() {
        return canal;
    }

    public Instant getDateEnvoi() {
        return dateEnvoi;
    }

    public boolean isLu() {
        return lu;
    }
}
