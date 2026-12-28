package ma.gmao.notification.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Sécurité du service : jeton JWT Keycloak exigé sur toutes les API.
 * Les rôles sont contrôlés méthode par méthode, avec @PreAuthorize dans les contrôleurs.
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) {
        JwtAuthenticationConverter convertisseur = new JwtAuthenticationConverter();
        convertisseur.setJwtGrantedAuthoritiesConverter(new RolesKeycloakConverter());

        return http
                // API sans session ni cookie : le jeton circule dans l'en-tête Authorization
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(acces -> acces
                        .requestMatchers("/actuator/health/**", "/actuator/info").permitAll()
                        // Le jeton est vérifié à l'ouverture de la session STOMP (WebSocketConfig)
                        .requestMatchers("/ws/notifications/**").permitAll()
                        .anyRequest().authenticated())
                // Jeton absent ou invalide → 401 ; réglages lus dans Config Server (issuer-uri, jwk-set-uri)
                .oauth2ResourceServer(serveur -> serveur
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(convertisseur)))
                .build();
    }
}
