package ma.gmao.notification.repository;

import java.util.Optional;

import ma.gmao.notification.entity.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/** Toujours filtré par destinataire : personne ne lit les notifications d'un autre. */
public interface NotificationRepository extends JpaRepository<Notification, Long> {

    Page<Notification> findByDestinataireId(String destinataireId, Pageable page);

    Page<Notification> findByDestinataireIdAndLu(String destinataireId, boolean lu, Pageable page);

    long countByDestinataireIdAndLuFalse(String destinataireId);

    Optional<Notification> findByIdAndDestinataireId(Long id, String destinataireId);
}
