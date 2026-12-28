# Notification Service

Prévient les bonnes personnes : dans l'application en temps réel et, pour les messages urgents, par e-mail. Port **8087**, base PostgreSQL `notification_db`. Sa configuration est servie par Config Server (`notification-service.yml` et `application.yml`).

## API

Appelées via la Gateway (`http://localhost:8080`), avec un jeton Keycloak. Contrats : [`openapi/notification-service.yaml`](../../docs/contrats/openapi/notification-service.yaml) et [`evenements/notifications.json`](../../docs/contrats/evenements/notifications.json). Chacun ne voit que ses propres notifications.

| Chemin | Effet |
| --- | --- |
| `GET /api/notifications/moi?lu=` | Mes notifications, de la plus récente à la plus ancienne |
| `GET /api/notifications/moi/compteur` | Nombre de notifications non lues |
| `PATCH /api/notifications/{id}/lu` | Marque une notification comme lue |
| WebSocket STOMP `/ws/notifications` | Abonnement `/user/queue/notifications`. Le jeton est envoyé dans la trame `CONNECT` (`Authorization: Bearer …`) |

## Fonctionnement

- Les autres services envoient leurs demandes sur l'exchange RabbitMQ `notifications` ; elles arrivent dans `notification.queue`. Une demande vise des utilisateurs, ou un rôle : une notification est alors créée pour chaque utilisateur de ce rôle, lu dans l'annuaire Keycloak (compte de service `gmao-notification`, gardé 5 minutes).
- Un message est traité une seule fois. Après 3 essais, il part dans `notification.queue.dlq`.
- Un e-mail en échec est signalé dans le journal ; la notification reste visible dans l'application.

## E-mails

Par défaut, les e-mails restent dans la boîte de test Mailpit (`http://localhost:8025`) : aucun ne sort. Pour de vrais envois, renseigner les variables `MAIL_*` dans `infrastructure/docker/.env` (exemple pour Gmail, avec un mot de passe d'application, dans `.env.example`).

## Tests

```bash
./mvnw -pl services/notification-service test
```

API sur une base H2, et diffusion avec un vrai client WebSocket.
