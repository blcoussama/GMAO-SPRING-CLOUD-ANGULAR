package ma.gmao.notification.messaging;

import java.util.List;
import java.util.UUID;

import ma.gmao.notification.config.RabbitConfig;
import ma.gmao.notification.service.NotificationService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/** Demandes de notification des autres services. */
@Component
public class NotificationConsommateur {

    private final TraitementUnique traitement;
    private final NotificationService notifications;

    public NotificationConsommateur(TraitementUnique traitement, NotificationService notifications) {
        this.traitement = traitement;
        this.notifications = notifications;
    }

    /** Vise des utilisateurs précis (destinataireIds), ou tous ceux d'un rôle. */
    public record Demande(UUID messageId, String type, List<String> destinataireIds, String role, String message,
                          boolean urgente) {
    }

    @RabbitListener(queues = RabbitConfig.FILE)
    public void recevoir(Demande demande) {
        traitement.traiterMessage(demande.messageId(), demande.type(), () -> notifications.creer(demande));
    }
}
