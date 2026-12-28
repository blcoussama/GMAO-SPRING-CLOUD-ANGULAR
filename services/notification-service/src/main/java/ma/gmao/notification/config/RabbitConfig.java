package ma.gmao.notification.config;

import java.util.ArrayList;
import java.util.List;

import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarable;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

/** File des demandes de notification, durable, avec sa file de rejet ; messages en JSON. */
@Configuration
public class RabbitConfig {

    public static final String FILE = "notification.queue";

    @Bean
    Declarables fileDesNotifications() {
        TopicExchange exchange = new TopicExchange("notifications");
        Queue file = QueueBuilder.durable(FILE).deadLetterExchange("").deadLetterRoutingKey(FILE + ".dlq").build();
        List<Declarable> declarations = new ArrayList<>(
                List.of(exchange, file, QueueBuilder.durable(FILE + ".dlq").build()));
        for (String cle : List.of("technicien.*", "maintenance.*", "magasin.*", "admin.*")) {
            declarations.add(BindingBuilder.bind(file).to(exchange).with(cle));
        }
        return new Declarables(declarations);
    }

    @Bean
    MessageConverter messagesJson(JsonMapper json) {
        return new JacksonJsonMessageConverter(json);
    }
}
