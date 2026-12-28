package ma.gmao.notification.dto;

import java.time.Instant;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonInclude;

/** Format d'erreur commun à toutes les API ; details est absent de la réponse quand il est vide. */
public record ErreurDto(
        int status,
        String code,
        String message,
        Instant timestamp,
        @JsonInclude(JsonInclude.Include.NON_EMPTY) Map<String, Object> details) {
}
