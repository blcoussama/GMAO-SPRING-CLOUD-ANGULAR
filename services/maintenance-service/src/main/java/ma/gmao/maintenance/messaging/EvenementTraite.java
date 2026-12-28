package ma.gmao.maintenance.messaging;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

/** Événement déjà traité par ce service. */
@Entity
public class EvenementTraite {

    @Id
    private UUID eventId;

    private String type;

    private Instant dateTraitement;

    protected EvenementTraite() {
        // Exigé par JPA
    }

    public EvenementTraite(UUID eventId, String type, Instant dateTraitement) {
        this.eventId = eventId;
        this.type = type;
        this.dateTraitement = dateTraitement;
    }

    public UUID getEventId() {
        return eventId;
    }

    public String getType() {
        return type;
    }

    public Instant getDateTraitement() {
        return dateTraitement;
    }
}
