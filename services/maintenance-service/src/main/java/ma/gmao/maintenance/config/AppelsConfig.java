package ma.gmao.maintenance.config;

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
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.security.oauth2.client.AuthorizedClientServiceOAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.InMemoryOAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;

/** Appels aux autres services : jeton transmis, 3 essais, puis disjoncteur et valeur de repli. */
@Configuration
@EnableFeignClients(basePackages = "ma.gmao.maintenance.client")
@EnableScheduling
public class AppelsConfig {

    @Bean
    OAuth2AuthorizedClientManager comptesDeService(ClientRegistrationRepository comptes) {
        return new AuthorizedClientServiceOAuth2AuthorizedClientManager(comptes,
                new InMemoryOAuth2AuthorizedClientService(comptes));
    }

    @Bean
    RequestInterceptor jetonTransmis(Jetons jetons) {
        return requete -> requete.header(HttpHeaders.AUTHORIZATION, "Bearer " + jetons.courant());
    }

    /** Nouvel essai seulement si le service n'a pas répondu ; les appels concernés peuvent être répétés sans effet. */
    @Bean
    Retryer troisEssais() {
        return new Retryer.Default(100, 500, 3);
    }

    /**
     * Circuit ouvert à 50 % d'échecs sur 10 appels, réouverture testée après 10 s. Une réponse 4xx vient d'un
     * service qui fonctionne : elle ne compte pas comme un échec.
     */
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
