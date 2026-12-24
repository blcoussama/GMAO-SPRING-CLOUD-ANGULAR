# Equipement Service

Équipements de l'usine, leurs ateliers et leur criticité. Port **8081**, base PostgreSQL `equipement_db`. Sa configuration est servie par Config Server (`equipement-service.yml` et `application.yml`).

## Lancement

Depuis la racine du dépôt, après Config Server et Eureka, avec PostgreSQL et Keycloak démarrés (`infrastructure/docker`). Les identifiants de la base sont lus dans `DB_USERNAME` et `DB_PASSWORD`, ici à partir du fichier `.env` :

```bash
( set -a; . infrastructure/docker/.env; set +a
  DB_USERNAME="$POSTGRES_USER" DB_PASSWORD="$POSTGRES_PASSWORD" \
  ./mvnw -pl services/equipement-service spring-boot:run )
```

Une valeur de `.env` qui contient un espace doit être entre guillemets simples. Après le démarrage, la Gateway peut répondre 503 pendant une à deux minutes, le temps de trouver le service dans Eureka.

## API

Appelées via la Gateway (`http://localhost:8080`), avec un jeton Keycloak. Contrat complet : [`docs/contrats/openapi/equipement-service.yaml`](../../docs/contrats/openapi/equipement-service.yaml).

| Méthode et chemin | Rôles | Effet |
| --- | --- | --- |
| `GET /api/equipements` | Tous, et `SERVICE` | Liste paginée, triée par code |
| `GET /api/equipements/{id}` | Tous | Fiche d'un équipement |
| `POST /api/equipements` | `RESP_MAINTENANCE`, `ADMIN` | Création, à l'état `EN_SERVICE` |
| `PUT /api/equipements/{id}` | `RESP_MAINTENANCE`, `ADMIN` | Modification, dont la criticité ; l'état ne change pas |
| `PATCH /api/equipements/{id}/archivage` | `RESP_MAINTENANCE`, `ADMIN` | Archivage |
| `GET /api/ateliers` | Tous | Ateliers et leur site |

Paramètres facultatifs de la liste : `page` (à partir de 0), `size` (20 par défaut, 1000 au plus), `statut`, `atelierId`, `criticite` et `recherche` (texte cherché dans le code et la désignation, sans tenir compte des majuscules).

## Règles

- Criticité : 1 (critique), 2 (importante) ou 3 (secondaire).
- Le code d'un équipement est unique.
- Un équipement déjà archivé ne peut pas l'être une seconde fois.
- Chaque création, modification et archivage est enregistré dans `historique_equipement` : action, utilisateur (identifiant Keycloak) et date.

| Code d'erreur | Statut | Cas |
| --- | --- | --- |
| `VALIDATION_ECHOUEE` | 400 | Champ manquant ou invalide, message par champ dans `details` |
| `ACCES_REFUSE` | 403 | Rôle insuffisant |
| `EQUIPEMENT_INTROUVABLE`, `ATELIER_INTROUVABLE` | 404 | Identifiant inconnu |
| `CODE_EQUIPEMENT_DEJA_UTILISE` | 409 | Code porté par un autre équipement |
| `EQUIPEMENT_ARCHIVE` | 409 | Équipement déjà archivé |

## Base de données

Les tables sont créées au démarrage par les migrations Flyway (`src/main/resources/db/migration`) ; Hibernate vérifie seulement qu'elles correspondent aux entités. Une migration déjà fusionnée ne se modifie pas : ajouter un fichier `V<n>__<description>.sql`. La migration `V2` insère quatre ateliers fictifs.

## Tests

```bash
./mvnw -pl services/equipement-service test
```

Tests unitaires des règles et tests des API avec des jetons simulés, sur une base H2 en mémoire : ni Docker ni autre service n'est nécessaire.
