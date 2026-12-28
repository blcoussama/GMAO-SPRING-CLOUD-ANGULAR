package ma.gmao.maintenance.messaging;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** Demandes de notification envoyées au Notification Service, une fois la transaction validée. */
@Component
public class Notifications {

    public static final String EXCHANGE = "notifications";

    private static final Logger log = LoggerFactory.getLogger(Notifications.class);

    private final ApplicationEventPublisher application;
    private final RabbitTemplate rabbit;
    private final String source;

    public Notifications(ApplicationEventPublisher application, RabbitTemplate rabbit,
                         @Value("${spring.application.name}") String source) {
        this.application = application;
        this.rabbit = rabbit;
        this.source = source;
    }

    /** Rôle prévenu, et début de la clé de routage. */
    public enum Destinataire {
        MAINTENANCE("RESP_MAINTENANCE"), MAGASIN("MAGASINIER"), ADMIN("ADMIN");

        private final String role;

        Destinataire(String role) {
            this.role = role;
        }
    }

    /** Message au format du contrat ; urgente : envoyé aussi par e-mail. */
    public record Message(UUID messageId, String type, Instant occurredAt, String source,
                          List<String> destinataireIds, String role, String message, boolean urgente) {
    }

    public record Envoi(String cle, Message message) {
    }

    public void prevenir(Destinataire destinataire, String type, String texte, boolean urgente) {
        preparer(destinataire.name(), type, List.of(), destinataire.role, texte, urgente);
    }

    /** Sans effet si personne n'est concerné. */
    public void prevenirTechniciens(Collection<String> technicienIds, String type, String texte) {
        if (!technicienIds.isEmpty()) {
            preparer("TECHNICIEN", type, List.copyOf(technicienIds), null, texte, false);
        }
    }

    private void preparer(String prefixe, String type, List<String> ids, String role, String texte,
                          boolean urgente) {
        String cle = (prefixe + "." + type).toLowerCase(Locale.ROOT).replace('_', '-');
        application.publishEvent(new Envoi(cle,
                new Message(UUID.randomUUID(), type, Instant.now(), source, ids, role, texte, urgente)));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void envoyer(Envoi envoi) {
        try {
            rabbit.convertAndSend(EXCHANGE, envoi.cle(), envoi.message());
        } catch (RuntimeException e) {
            // Une notification perdue ne doit pas faire échouer l'action de l'utilisateur
            log.error("Notification {} non envoyée : {}", envoi.cle(), e.toString());
        }
    }
}
