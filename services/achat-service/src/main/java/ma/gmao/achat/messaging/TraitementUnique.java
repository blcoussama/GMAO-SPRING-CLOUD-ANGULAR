package ma.gmao.achat.messaging;

import java.time.Instant;
import java.util.UUID;
import java.util.function.Consumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Traite chaque événement une seule fois : un événement déjà reçu est ignoré. */
@Component
public class TraitementUnique {

    private static final Logger log = LoggerFactory.getLogger(TraitementUnique.class);

    private final EvenementTraiteRepository traites;
    private final JsonMapper json;

    public TraitementUnique(EvenementTraiteRepository traites, JsonMapper json) {
        this.traites = traites;
        this.json = json;
    }

    /** L'effet et la trace de l'événement sont enregistrés dans la même transaction. */
    @Transactional
    public void traiter(String message, Consumer<Evenement> traitement) {
        Evenement evenement = json.readValue(message, Evenement.class);
        if (traites.existsById(evenement.eventId())) {
            log.info("Événement {} {} déjà traité : ignoré", evenement.type(), evenement.eventId());
            return;
        }
        traitement.accept(evenement);
        traites.save(new EvenementTraite(evenement.eventId(), evenement.type(), Instant.now()));
    }

    /** Même règle pour un message RabbitMQ, reconnu par son messageId. */
    @Transactional
    public void traiterMessage(UUID messageId, String type, Runnable traitement) {
        if (traites.existsById(messageId)) {
            log.info("Message {} {} déjà traité : ignoré", type, messageId);
            return;
        }
        traitement.run();
        traites.save(new EvenementTraite(messageId, type, Instant.now()));
    }

    /** Contenu de l'événement ; les champs inutiles au service sont ignorés. */
    public <T> T lire(JsonNode contenu, Class<T> type) {
        return json.treeToValue(contenu, type);
    }
}
