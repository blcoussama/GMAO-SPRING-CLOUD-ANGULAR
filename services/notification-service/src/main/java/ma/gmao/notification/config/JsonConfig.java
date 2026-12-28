package ma.gmao.notification.config;

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.DeserializationFeature;

/** Lecture stricte des nombres : une quantité de 1.5 est refusée, pas tronquée à 1. */
@Configuration
public class JsonConfig {

    @Bean
    JsonMapperBuilderCustomizer nombresEntiersStricts() {
        return json -> json.disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT);
    }
}
