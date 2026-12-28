package ma.gmao.gateway.config;

import java.time.Duration;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsConfigurationSource;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;

/**
 * Sécurité de la Gateway : jeton JWT Keycloak exigé avant tout routage, CORS limité au front.
 * Les rôles ne sont pas contrôlés ici : chaque service revérifie le jeton et applique ses règles.
 */
@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    @Bean
    SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http) {
        return http
                // API sans session ni cookie : le jeton circule dans l'en-tête Authorization
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                // Traité avant l'authentification : une requête préliminaire (sans jeton) reçoit sa réponse CORS
                .cors(Customizer.withDefaults())
                .authorizeExchange(acces -> acces
                        .pathMatchers("/actuator/health/**", "/actuator/info").permitAll()
                        // Le navigateur ne peut pas joindre de jeton à l'ouverture du WebSocket :
                        // notification-service le vérifie dans la trame STOMP CONNECT
                        .pathMatchers("/ws/notifications/**").permitAll()
                        // Documentation des API (Swagger UI et contrats) : lisible sans compte, aucune donnée
                        .pathMatchers(HttpMethod.GET, "/swagger-ui.html", "/contrats/**", "/webjars/swagger-ui/**")
                        .permitAll()
                        .anyExchange().authenticated())
                // Jeton absent ou invalide → 401 ; réglages lus dans Config Server (issuer-uri, jwk-set-uri)
                .oauth2ResourceServer(serveur -> serveur.jwt(Customizer.withDefaults()))
                .build();
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(
            @Value("${gmao.cors.allowed-origins}") List<String> originesAutorisees) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(originesAutorisees);
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        cors.setMaxAge(Duration.ofHours(1));

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", cors);
        return source;
    }
}
