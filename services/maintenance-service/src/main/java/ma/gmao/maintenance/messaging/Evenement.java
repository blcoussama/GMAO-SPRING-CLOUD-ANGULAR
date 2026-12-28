package ma.gmao.maintenance.messaging;

import java.time.Instant;
import java.util.UUID;

import tools.jackson.databind.JsonNode;

/** Format commun à tous les événements Kafka ; le contenu dépend du type. */
public record Evenement(UUID eventId, String type, Instant occurredAt, String source, JsonNode payload) {
}
