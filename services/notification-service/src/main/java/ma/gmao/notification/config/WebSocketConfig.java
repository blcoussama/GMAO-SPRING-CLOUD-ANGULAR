package ma.gmao.notification.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * Notifications en temps réel (STOMP sur WebSocket). Un navigateur ne peut pas ajouter d'en-tête Authorization à une
 * connexion WebSocket : le jeton arrive dans la trame CONNECT, et il est vérifié ici.
 */
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private static final String ABONNEMENT = "/user/queue/notifications";

    private final JwtDecoder jetons;
    private final String origine;

    public WebSocketConfig(JwtDecoder jetons, @Value("${gmao.websocket.origine}") String origine) {
        this.jetons = jetons;
        this.origine = origine;
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry adresses) {
        adresses.addEndpoint("/ws/notifications").setAllowedOrigins(origine);
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry broker) {
        broker.enableSimpleBroker("/queue");
        broker.setUserDestinationPrefix("/user");
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration canal) {
        canal.interceptors(new ChannelInterceptor() {
            @Override
            public Message<?> preSend(Message<?> message, MessageChannel destination) {
                StompHeaderAccessor trame = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
                if (trame != null && trame.getCommand() != null) {
                    controler(trame);
                }
                return message;
            }
        });
    }

    private void controler(StompHeaderAccessor trame) {
        StompCommand commande = trame.getCommand();
        if (commande == StompCommand.CONNECT) {
            trame.setUser(authentifier(trame.getFirstNativeHeader(HttpHeaders.AUTHORIZATION)));
        } else if (commande == StompCommand.SUBSCRIBE && !ABONNEMENT.equals(trame.getDestination())) {
            throw new MessagingException("Abonnement refusé : " + trame.getDestination());
        } else if (commande == StompCommand.SEND) {
            throw new MessagingException("L'envoi de messages n'est pas permis.");
        }
    }

    private JwtAuthenticationToken authentifier(String entete) {
        if (entete == null || !entete.startsWith("Bearer ")) {
            throw new MessagingException("Jeton absent.");
        }
        try {
            // Le nom de l'utilisateur est son identifiant Keycloak (claim sub)
            return new JwtAuthenticationToken(jetons.decode(entete.substring("Bearer ".length())));
        } catch (JwtException e) {
            throw new MessagingException("Jeton refusé.", e);
        }
    }
}
