package ma.gmao.notification.service;

import ma.gmao.notification.service.NotificationService.Creee;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** Diffuse une notification enregistrée : tout de suite à l'écran, et par e-mail si elle est urgente. */
@Service
public class DiffusionService {

    private static final Logger log = LoggerFactory.getLogger(DiffusionService.class);

    private final SimpMessagingTemplate ecran;
    private final JavaMailSender courrier;
    private final String expediteur;

    public DiffusionService(SimpMessagingTemplate ecran, JavaMailSender courrier,
                            @Value("${gmao.email.expediteur}") String expediteur) {
        this.ecran = ecran;
        this.courrier = courrier;
        this.expediteur = expediteur;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void diffuser(Creee creee) {
        ecran.convertAndSendToUser(creee.destinataireId(), "/queue/notifications", creee.notification());
        if (creee.email() != null && !creee.email().isBlank()) {
            envoyerEmail(creee);
        }
    }

    /** Un e-mail en échec est signalé dans le journal ; la notification reste visible dans l'application. */
    private void envoyerEmail(Creee creee) {
        SimpleMailMessage email = new SimpleMailMessage();
        email.setFrom(expediteur);
        email.setTo(creee.email());
        email.setSubject("[GMAO] Notification urgente");
        email.setText(creee.notification().message());
        try {
            courrier.send(email);
        } catch (MailException e) {
            log.error("E-mail non envoyé pour la notification {} : {}", creee.notification().id(), e.toString());
        }
    }
}
