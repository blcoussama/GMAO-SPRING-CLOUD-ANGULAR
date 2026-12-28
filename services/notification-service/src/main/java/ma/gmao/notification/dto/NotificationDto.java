package ma.gmao.notification.dto;

import java.time.Instant;

import ma.gmao.notification.entity.Canal;
import ma.gmao.notification.entity.Notification;

public record NotificationDto(Long id, String type, String message, boolean urgente, Canal canal, String role,
                              Instant dateEnvoi, boolean lu) {

    public static NotificationDto de(Notification notification) {
        return new NotificationDto(notification.getId(), notification.getType(), notification.getMessage(),
                notification.isUrgente(), notification.getCanal(), notification.getRole(),
                notification.getDateEnvoi(), notification.isLu());
    }
}
