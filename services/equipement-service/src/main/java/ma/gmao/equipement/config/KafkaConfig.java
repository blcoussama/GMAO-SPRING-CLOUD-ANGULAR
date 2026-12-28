package ma.gmao.equipement.config;

import org.apache.kafka.common.TopicPartition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

/** Lecture des événements : après 3 essais, un message en erreur part dans le topic « nom.DLT ». */
@Configuration
public class KafkaConfig {

    @Bean
    DefaultErrorHandler messagesEnErreur(KafkaTemplate<String, String> kafka) {
        DeadLetterPublishingRecoverer rejet = new DeadLetterPublishingRecoverer(kafka,
                (message, erreur) -> new TopicPartition(message.topic() + ".DLT", -1));
        return new DefaultErrorHandler(rejet, new FixedBackOff(500, 2));
    }
}
