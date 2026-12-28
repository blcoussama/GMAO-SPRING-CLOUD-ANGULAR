package ma.gmao.notification.messaging;

import java.time.Instant;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Traite chaque message une seule fois : un message déjà reçu est ignoré. */
@Component
public class TraitementUnique {

    private static final Logger log = LoggerFactory.getLogger(TraitementUnique.class);

    private final EvenementTraiteRepository traites;

    public TraitementUnique(EvenementTraiteRepository traites) {
        this.traites = traites;
    }

    /** L'effet et la trace du message sont enregistrés dans la même transaction. */
    @Transactional
    public void traiterMessage(UUID messageId, String type, Runnable traitement) {
        if (traites.existsById(messageId)) {
            log.info("Message {} {} déjà traité : ignoré", type, messageId);
            return;
        }
        traitement.run();
        traites.save(new EvenementTraite(messageId, type, Instant.now()));
    }
}
