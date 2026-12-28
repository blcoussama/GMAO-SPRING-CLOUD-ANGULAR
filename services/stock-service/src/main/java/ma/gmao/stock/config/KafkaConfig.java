package ma.gmao.stock.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

/**
 * Topics publiés par ce service, et lecture des événements : après 3 essais, un message en erreur part dans le
 * topic « nom.DLT ».
 */
@Configuration
public class KafkaConfig {

    @Bean
    KafkaAdmin.NewTopics topics() {
        return new KafkaAdmin.NewTopics(
                topic("reservation-events"), topic("reservation-events.DLT"),
                topic("stock-mouvements"), topic("stock-mouvements.DLT"),
                topic("reappro-alertes"), topic("reappro-alertes.DLT"));
    }

    private static NewTopic topic(String nom) {
        return TopicBuilder.name(nom).partitions(3).replicas(1).build();
    }

    @Bean
    DefaultErrorHandler messagesEnErreur(KafkaTemplate<String, String> kafka) {
        DeadLetterPublishingRecoverer rejet = new DeadLetterPublishingRecoverer(kafka,
                (message, erreur) -> new TopicPartition(message.topic() + ".DLT", -1));
        return new DefaultErrorHandler(rejet, new FixedBackOff(500, 2));
    }
}
