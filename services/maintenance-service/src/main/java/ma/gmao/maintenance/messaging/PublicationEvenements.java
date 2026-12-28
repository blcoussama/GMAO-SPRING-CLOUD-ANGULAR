package ma.gmao.maintenance.messaging;

import java.time.Instant;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import tools.jackson.databind.json.JsonMapper;

/** Publie un fait métier sur Kafka une fois la transaction validée : jamais pour une modification annulée. */
@Component
public class PublicationEvenements {

    private static final Logger log = LoggerFactory.getLogger(PublicationEvenements.class);

    private final ApplicationEventPublisher application;
    private final KafkaTemplate<String, String> kafka;
    private final JsonMapper json;
    private final String source;

    public PublicationEvenements(ApplicationEventPublisher application, KafkaTemplate<String, String> kafka,
                                 JsonMapper json, @Value("${spring.application.name}") String source) {
        this.application = application;
        this.kafka = kafka;
        this.json = json;
        this.source = source;
    }

    /** Fait en attente d'envoi ; son type est le nom de la classe du contenu. */
    public record Fait(String topic, String cle, Object contenu) {
    }

    /** À appeler dans la transaction. Les événements de même clé gardent leur ordre. */
    public void publier(String topic, Long cle, Object contenu) {
        application.publishEvent(new Fait(topic, cle.toString(), contenu));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void envoyer(Fait fait) {
        String type = fait.contenu().getClass().getSimpleName();
        try {
            Evenement evenement = new Evenement(UUID.randomUUID(), type, Instant.now(), source,
                    json.valueToTree(fait.contenu()));
            kafka.send(fait.topic(), fait.cle(), json.writeValueAsString(evenement)).whenComplete((envoi, erreur) -> {
                if (erreur != null) {
                    log.error("Événement {} non publié sur {} : {}", type, fait.topic(), erreur.toString());
                }
            });
        } catch (RuntimeException e) {
            // La modification est déjà enregistrée : une panne de Kafka ne doit pas la faire échouer
            log.error("Événement {} non publié sur {} : {}", type, fait.topic(), e.toString());
        }
    }
}
