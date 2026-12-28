package ma.gmao.notification.service;

import java.time.Instant;
import java.util.List;

import ma.gmao.notification.client.AnnuaireKeycloak;
import ma.gmao.notification.client.AnnuaireKeycloak.Utilisateur;
import ma.gmao.notification.dto.CompteurDto;
import ma.gmao.notification.dto.NotificationDto;
import ma.gmao.notification.entity.Notification;
import ma.gmao.notification.exception.MetierException;
import ma.gmao.notification.messaging.NotificationConsommateur.Demande;
import ma.gmao.notification.repository.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Notifications de chaque utilisateur : création, historique et lecture. */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository notifications;
    private final AnnuaireKeycloak annuaire;
    private final ApplicationEventPublisher application;

    public NotificationService(NotificationRepository notifications, AnnuaireKeycloak annuaire,
                               ApplicationEventPublisher application) {
        this.notifications = notifications;
        this.annuaire = annuaire;
        this.application = application;
    }

    /** À diffuser une fois la transaction validée ; email est null si aucun e-mail n'est à envoyer. */
    public record Creee(String destinataireId, String email, NotificationDto notification) {
    }

    /** Une notification par destinataire. */
    @Transactional
    public void creer(Demande demande) {
        List<String> ids = demande.destinataireIds() == null ? List.of() : demande.destinataireIds();
        if (ids.isEmpty() || demande.urgente()) {
            List<Utilisateur> destinataires = annuaire.utilisateurs().stream()
                    .filter(utilisateur -> ids.isEmpty() ? utilisateur.roles().contains(demande.role())
                            : ids.contains(utilisateur.id()))
                    .toList();
            if (destinataires.isEmpty()) {
                log.warn("Notification {} sans destinataire (rôle {})", demande.type(), demande.role());
            }
            destinataires.forEach(utilisateur -> creer(demande, utilisateur.id(),
                    demande.urgente() ? utilisateur.email() : null));
        } else {
            ids.forEach(id -> creer(demande, id, null));
        }
    }

    private void creer(Demande demande, String destinataireId, String email) {
        Notification notification = notifications.save(new Notification(destinataireId, demande.role(),
                demande.type(), demande.message(), demande.urgente(), Instant.now()));
        application.publishEvent(new Creee(destinataireId, email, NotificationDto.de(notification)));
    }

    /** De la plus récente à la plus ancienne ; lu absent : toutes. */
    @Transactional(readOnly = true)
    public Page<NotificationDto> lister(String destinataireId, Boolean lu, Pageable page) {
        Pageable pageTriee = PageRequest.of(page.getPageNumber(), page.getPageSize(),
                Sort.by(Sort.Direction.DESC, "dateEnvoi", "id"));
        return (lu == null ? notifications.findByDestinataireId(destinataireId, pageTriee)
                : notifications.findByDestinataireIdAndLu(destinataireId, lu, pageTriee)).map(NotificationDto::de);
    }

    @Transactional(readOnly = true)
    public CompteurDto compter(String destinataireId) {
        return new CompteurDto(notifications.countByDestinataireIdAndLuFalse(destinataireId));
    }

    @Transactional
    public NotificationDto marquerLue(Long id, String destinataireId) {
        Notification notification = notifications.findByIdAndDestinataireId(id, destinataireId)
                .orElseThrow(() -> MetierException.notificationIntrouvable(id));
        notification.marquerLue();
        return NotificationDto.de(notification);
    }
}
