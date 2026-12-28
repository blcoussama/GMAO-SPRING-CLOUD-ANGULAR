package ma.gmao.notification.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.client.AuthorizedClientServiceOAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.InMemoryOAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;

/** Compte de service gmao-notification, qui lit l'annuaire Keycloak. */
@Configuration
public class CompteDeServiceConfig {

    @Bean
    OAuth2AuthorizedClientManager comptesDeService(ClientRegistrationRepository comptes) {
        return new AuthorizedClientServiceOAuth2AuthorizedClientManager(comptes,
                new InMemoryOAuth2AuthorizedClientService(comptes));
    }
}
