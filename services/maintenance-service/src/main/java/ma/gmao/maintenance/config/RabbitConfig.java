package ma.gmao.maintenance.config;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

/** Exchange des demandes de notification ; messages en JSON. */
@Configuration
public class RabbitConfig {

    @Bean
    TopicExchange exchangeNotifications() {
        return new TopicExchange("notifications");
    }

    @Bean
    MessageConverter messagesJson(JsonMapper json) {
        return new JacksonJsonMessageConverter(json);
    }
}
