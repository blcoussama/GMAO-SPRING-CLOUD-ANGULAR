# Contrats d'API et d'événements

Ce dossier décrit **tous les échanges entre les services** de la GMAO : les API REST (appelées par l'interface Angular via la Gateway, ou par un autre service via OpenFeign) et les messages asynchrones (Kafka, RabbitMQ). Les contrats sont écrits avant le code : contrôleurs, DTO, clients Feign, producteurs et consommateurs d'événements les suivent, et la documentation générée par chaque service (Swagger UI) doit leur correspondre.

| Dossier | Contenu | Format |
| --- | --- | --- |
| `openapi/` | Un fichier par service, `<service>-service.yaml` : endpoints `/api` et `/internal`, DTO, codes d'erreur, rôles | OpenAPI 3.1 (YAML) |
| `evenements/` | Un fichier par topic Kafka ou exchange RabbitMQ, `<topic>.json` : enveloppe, types d'événements, champs, clé, producteurs, consommateurs, exemples | JSON Schema 2020-12 |

| Service | Contrat REST | Publie | Consomme |
| --- | --- | --- | --- |
| Equipement | `openapi/equipement-service.yaml` | — | `ot-events` |
| Maintenance | `openapi/maintenance-service.yaml` | `ot-events`, `notifications` | `reservation-events` |
| Stock | `openapi/stock-service.yaml` | `reservation-events`, `stock-mouvements`, `reappro-alertes`, `notifications` | `ot-events`, `achat-events` |
| Achat | `openapi/achat-service.yaml` | `achat-events`, `commandes-fournisseurs`, `notifications` | `reappro-alertes`, `commandes-confirmations` |
| Batch | `openapi/batch-service.yaml` | `notifications` | `stock-mouvements` |
| Analytics | `openapi/analytics-service.yaml` | — | `ot-events`, `reservation-events`, `stock-mouvements`, `reappro-alertes`, `achat-events` |
| Notification | `openapi/notification-service.yaml` | — | `notifications` |

Le simulateur fournisseur (composant de l'Achat Service) consomme `commandes-fournisseurs` et publie `commandes-confirmations`.

## Conventions

- **Chaque fichier se suffit à lui-même** : aucun `$ref` vers un autre fichier. Le schéma d'erreur, la pagination et l'enveloppe des événements sont donc répétés dans chaque fichier.
- **Chemins** : `/api/**` est exposé par la Gateway (`http://localhost:8080`), avec le même chemin dans le contrôleur ; `/internal/**` n'est appelé que d'un service à l'autre (nom Eureka) et n'est jamais routé par la Gateway.
- **Sécurité** : chaque appel porte un jeton JWT Keycloak (realm `gmao`).
  - `x-roles` : rôles de realm acceptés (`@PreAuthorize`) ;
  - `x-restriction` : limite supplémentaire contrôlée dans le service (un technicien n'agit que sur ses OT) ;
  - `x-comptes-service` : clients de service qui appellent l'endpoint sans utilisateur connecté (`gmao-batch` a le rôle `ADMIN`, `gmao-maintenance` et `gmao-analytics` le rôle `SERVICE`) ;
  - `x-appelants` : services qui appellent un chemin `/internal`.
- **Traçabilité** : `x-exigences` donne les identifiants des exigences fonctionnelles couvertes (`EQ-`, `MT-`, `ST-`, `AC-`, `BT-`, `AN-`, `NT-`).
- **Erreurs** : `{ status, code, message, timestamp, details? }` ; `code` métier en majuscules (`STOCK_INSUFFISANT`), `message` en français ; `details` facultatif (message par champ pour `VALIDATION_ECHOUEE`, données utiles à l'écran pour certaines erreurs, par exemple `{ otId, numero }` pour `OT_DEJA_EN_COURS`).
  Quatre codes techniques, communs à tous les services, ne sont pas répétés dans chaque contrat : `REQUETE_INVALIDE` (chemin inconnu, méthode non autorisée… ; statut HTTP d'origine), `ERREUR_INTERNE` (500, erreur imprévue ; le détail reste dans les journaux), `MODIFICATION_SIMULTANEE` (409, la donnée vient d'être modifiée par quelqu'un d'autre : la recharger) et `SERVICE_INDISPONIBLE` (503, un composant indispensable à la demande ne répond pas).
- **Pagination** : `?page=` (à partir de 0) et `?size=` ; réponse `{ content, page: { size, number, totalElements, totalPages } }` (sérialisation `PagedModel` de Spring Data).
- **Dates** : horodatages en `Instant` UTC (ISO 8601, suffixe `Z`) ; dates simples en `LocalDate` ; mois en `YYYY-MM`.
- **Événements Kafka** : enveloppe `{ eventId, type, occurredAt, source, payload }`, publiés après validation de la transaction ; la clé de partition (`otId` ou `pieceId`) garantit l'ordre des événements d'un même objet ; un message en erreur après 3 essais part dans `<topic>.DLT`.
- **Messages RabbitMQ** : champs à plat avec `messageId` et `occurredAt` ; files durables liées à une file de rejet `*.dlq` ; accusé de traitement après traitement réussi.
- **Idempotence** : tout consommateur ignore un `eventId` ou un `messageId` déjà traité.

## Lire un fichier d'événements

- `x-canal` : topic ou exchange, clé, producteur(s), consommateur(s), file d'erreurs ;
- `properties.type` : les types d'événements du canal ; `allOf` associe à chaque type le schéma de son `payload`, défini dans `$defs` ;
- `examples` : des messages complets, conformes au schéma.

## Vérification

Les fichiers peuvent être vérifiés avec Python (`pyyaml`, `jsonschema`) : syntaxe YAML et JSON, références internes, validité des schémas, et conformité des exemples d'événements à leur schéma.

## Modifier un contrat

Par Pull Request, comme le code : un contrat engage le producteur et tous ses consommateurs. La PR qui change un endpoint ou un événement met à jour le contrat et le code des deux côtés.
