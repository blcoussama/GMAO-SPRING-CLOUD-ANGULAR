# Achat Service

Demandes d'achat, fournisseurs, commandes et réceptions. Port **8084**, base PostgreSQL `achat_db`. Sa configuration est servie par Config Server (`achat-service.yml` et `application.yml`).

## Lancement

Depuis la racine du dépôt, après Config Server et Eureka, avec PostgreSQL, Keycloak, Kafka et RabbitMQ démarrés (`infrastructure/docker`). Les identifiants de la base et de RabbitMQ sont lus dans le fichier `.env` :

```bash
( set -a; . infrastructure/docker/.env; set +a
  DB_USERNAME="$POSTGRES_USER" DB_PASSWORD="$POSTGRES_PASSWORD" \
  ./mvnw -pl services/achat-service spring-boot:run )
```

## API

Appelées via la Gateway (`http://localhost:8080`), avec un jeton Keycloak. Contrat complet : [`docs/contrats/openapi/achat-service.yaml`](../../docs/contrats/openapi/achat-service.yaml). Lecture : `MAGASINIER`, `ADMIN`, `RESP_MAINTENANCE` ; écriture : `MAGASINIER`, `ADMIN`. Un technicien n'a aucun accès.

| Méthode et chemin | Effet |
| --- | --- |
| `GET /api/demandes-achat`, `GET /api/demandes-achat/{id}` | Demandes d'achat, urgentes en tête |
| `POST /api/demandes-achat` | Demande saisie à la main |
| `PATCH /api/demandes-achat/{id}` | Valider, modifier la quantité ou rejeter avec un motif |
| `GET /api/fournisseurs`, `GET`, `PUT /api/fournisseurs/{id}`, `POST /api/fournisseurs` | Fournisseurs |
| `GET /api/commandes`, `GET /api/commandes/{id}` | Commandes, avec leurs lignes, leurs réceptions et leur retard |
| `POST /api/commandes` | Regroupe des demandes validées d'un même fournisseur |
| `POST /api/commandes/{id}/receptions` | Réception totale ou partielle |
| `POST /api/commandes/{id}/annulation` | Annule ce qui n'est pas reçu |

## Règles

- Une seule demande d'achat ouverte (`CREEE` ou `VALIDEE`) par pièce. Une nouvelle alerte complète sa quantité, et la rend urgente si un OT est bloqué.
- Une alerte n'achète jamais deux fois : ce qui a déjà été demandé ou commandé est déduit.
- `CREEE` → `VALIDEE` ou `REJETEE` → `COMMANDEE`.
- `ENVOYEE` → `CONFIRMEE` → `PARTIELLEMENT_RECUE` → `RECUE`, ou `ANNULEE` avant la réception complète.
- Une commande est en retard quand sa date de livraison est dépassée sans réception complète.

## Échanges

| Canal | Sens | Contenu |
| --- | --- | --- |
| Kafka `reappro-alertes` | Lu | Alertes du Stock Service |
| Kafka `achat-events` | Publié | Demandes, commandes et réceptions, un événement par pièce |
| RabbitMQ `commandes-fournisseurs` | Envoyé | Commande, une fois enregistrée |
| RabbitMQ `commandes-confirmations` | Lu | Date de livraison confirmée |

Le magasinier est prévenu de chaque nouvelle demande d'achat et, chaque jour à 07:00, des commandes en retard (exchange RabbitMQ `notifications`).

Le fournisseur est simulé dans ce service : il confirme chaque commande après quelques secondes (`gmao.simulateur-fournisseur.actif` et `.delai`), avec une livraison dans le plus long des délais des pièces commandées.

Chaque message est traité une seule fois (`evenement_traite`). Après 3 essais, un message en erreur part dans `<topic>.DLT` (Kafka) ou `<file>.dlq` (RabbitMQ).

## Tests

```bash
./mvnw -pl services/achat-service test
```
