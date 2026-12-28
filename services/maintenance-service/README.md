# Maintenance Service

Pannes et ordres de travail (OT), du signalement à la clôture. Port **8082**, base PostgreSQL `maintenance_db`. Sa configuration est servie par Config Server (`maintenance-service.yml` et `application.yml`).

## Lancement

Depuis la racine du dépôt, après Config Server et Eureka, avec PostgreSQL et Keycloak démarrés (`infrastructure/docker`). Les identifiants de la base et le secret du compte de service sont lus dans le fichier `.env` :

```bash
( set -a; . infrastructure/docker/.env; set +a
  DB_USERNAME="$POSTGRES_USER" DB_PASSWORD="$POSTGRES_PASSWORD" \
  ./mvnw -pl services/maintenance-service spring-boot:run )
```

## API

Appelées via la Gateway (`http://localhost:8080`), avec un jeton Keycloak. Contrat complet : [`docs/contrats/openapi/maintenance-service.yaml`](../../docs/contrats/openapi/maintenance-service.yaml).

| Méthode et chemin | Rôles | Effet |
| --- | --- | --- |
| `POST /api/pannes?confirmer=` | `TECHNICIEN`, `RESP_MAINTENANCE`, `ADMIN` | Signale une panne et crée son OT |
| `GET /api/ot`, `GET /api/ot/{id}` | Tous (technicien : ses OT) | Liste triée par priorité puis ancienneté ; fiche complète |
| `POST /api/ot` | `RESP_MAINTENANCE`, `ADMIN` | Crée un OT préventif : sans panne, déjà planifié, hors indicateurs de temps d'arrêt |
| `PUT /api/ot/{id}/planification` | `RESP_MAINTENANCE`, `ADMIN` | Techniciens affectés et priorité |
| `PATCH /api/ot/{id}/statut` | `TECHNICIEN` (ses OT), `RESP_MAINTENANCE`, `ADMIN` | Passe à `EN_DIAGNOSTIC`, `EN_REPARATION` ou `TERMINE` |
| `GET /api/ot/{id}/pieces-proposees` | Tous (technicien : ses OT) | Nomenclature de l'équipement |
| `POST /api/ot/{id}/besoins-pieces` | Tous (technicien : ses OT) | Demande de pièces, réservées dans le Stock Service |
| `PUT /api/ot/{id}/compte-rendu` | `TECHNICIEN` (ses OT), `ADMIN` | Saisie ou correction du compte rendu |
| `POST /api/ot/{id}/validation` | `RESP_MAINTENANCE`, `ADMIN` | Valide (clôture) ou renvoie le compte rendu |
| `POST /api/ot/{id}/annulation` | `RESP_MAINTENANCE`, `ADMIN` | Annule l'OT, avec un motif |
| `GET /api/techniciens` | `RESP_MAINTENANCE`, `ADMIN` | Techniciens de l'annuaire Keycloak |
| `GET /internal/pannes?equipementId=` | Tous | Historique des pannes, pour Equipement ; jamais routé par la Gateway |

## Règles

- Priorité d'un OT : criticité de l'équipement, remontée d'un niveau si la gravité est élevée.
- Un équipement qui a déjà un OT en cours : second OT seulement avec `confirmer=true`.
- `CREE` → `PLANIFIE` → `EN_DIAGNOSTIC` → `EN_REPARATION` → `TERMINE` → `CLOTURE`. `EN_ATTENTE_PIECE` est automatique, quand une réservation est partielle. Les règles sont dans `OrdreTravail`.
- La réparation ne commence pas tant qu'une pièce manque ; l'OT ne se termine pas sans compte rendu.
- Chaque statut garde son auteur, son début et sa fin.

## Appels aux autres services

OpenFeign, délai de 2 s, 3 essais, puis disjoncteur Resilience4j. Le jeton de l'utilisateur est transmis ; sans utilisateur, celui du compte de service `gmao-maintenance`.

| Service | Usage | S'il ne répond pas |
| --- | --- | --- |
| Equipement | Criticité au signalement | Priorité 2 |
| Equipement | Pièces proposées | Aucune proposition (`disponible = false`) |
| Stock | Réservation des pièces | Réponse 202 ; demande renvoyée chaque minute avec le même identifiant |
| Keycloak | Liste des techniciens, gardée 5 minutes | Erreur 503 `SERVICE_INDISPONIBLE` |

## Événements Kafka

- **Publie** `ot-events` : création, statut, priorité, affectation, clôture et annulation d'un OT.
- **Lit** `reservation-events` : une pièce manque → l'OT passe `EN_ATTENTE_PIECE` ; tout est réservé → la réparation est autorisée.

Un événement est publié après la validation de la transaction, et traité une seule fois (`evenement_traite`). Après 3 essais, un message en erreur part dans `<topic>.DLT`.

## Notifications

Demandes envoyées au Notification Service par RabbitMQ : panne signalée, OT affecté, pièces prêtes, réservation transférée ou réduite, OT à valider, compte rendu renvoyé. Toutes les heures, le responsable est prévenu des OT qui attendent une pièce depuis plus de 24 h (délai lu dans les paramètres du Batch Service), une seule fois par attente.

## Tests

```bash
./mvnw -pl services/maintenance-service test
```

Règles de l'OT, API avec des jetons simulés sur une base H2, et appels HTTP réels vers des services simulés.
