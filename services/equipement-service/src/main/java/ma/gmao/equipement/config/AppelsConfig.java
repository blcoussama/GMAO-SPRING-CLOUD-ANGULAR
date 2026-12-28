package ma.gmao.equipement.config;

import java.time.Duration;

import feign.FeignException;
import feign.RequestInterceptor;
import feign.Retryer;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/** Appel à Maintenance avec le jeton de l'utilisateur : 3 essais, puis disjoncteur et valeur de repli. */
@Configuration
@EnableFeignClients(basePackages = "ma.gmao.equipement.client")
public class AppelsConfig {

    @Bean
    RequestInterceptor jetonTransmis() {
        return requete -> {
            if (SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken utilisateur) {
                requete.header(HttpHeaders.AUTHORIZATION, "Bearer " + utilisateur.getToken().getTokenValue());
            }
        };
    }

    @Bean
    Retryer troisEssais() {
        return new Retryer.Default(100, 500, 3);
    }

    /** Circuit ouvert à 50 % d'échecs sur 10 appels, réouverture testée après 10 s. */
    @Bean
    CircuitBreakerRegistry disjoncteurs() {
        return CircuitBreakerRegistry.of(CircuitBreakerConfig.custom()
                .slidingWindowSize(10)
                .minimumNumberOfCalls(10)
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofSeconds(10))
                .ignoreExceptions(FeignException.FeignClientException.class)
                .build());
    }
}
