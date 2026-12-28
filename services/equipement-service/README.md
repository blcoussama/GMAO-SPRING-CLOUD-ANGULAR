# Equipement Service

Équipements de l'usine, leurs ateliers, leur criticité et leur nomenclature (pièces montées). Port **8081**, base PostgreSQL `equipement_db`. Sa configuration est servie par Config Server (`equipement-service.yml` et `application.yml`).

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
| `GET /api/equipements/{id}/pannes` | Tous | Historique des pannes, lu dans Maintenance ; `disponible = false` s'il ne répond pas |
| `GET /api/equipements/{id}/nomenclature` | Tous | Pièces montées et leur quantité, dans l'ordre d'ajout |
| `POST /api/equipements/{id}/nomenclature` | `RESP_MAINTENANCE`, `ADMIN` | Ajout d'une pièce (`pieceId`, `quantiteMontee`) |
| `DELETE /api/equipements/{id}/nomenclature/{ligneId}` | `RESP_MAINTENANCE`, `ADMIN` | Retrait d'une pièce |
| `GET /api/ateliers` | Tous | Ateliers et leur site |

Paramètres facultatifs de la liste : `page` (à partir de 0), `size` (20 par défaut, 1000 au plus), `statut`, `atelierId`, `criticite` et `recherche` (texte cherché dans le code et la désignation, sans tenir compte des majuscules).

Appel interne, d'un service à l'autre, jamais routé par la Gateway :

| Méthode et chemin | Rôle | Effet |
| --- | --- | --- |
| `GET /internal/nomenclatures` | `ADMIN` (compte de service `gmao-batch`) | Criticité de chaque pièce présente dans une nomenclature |

## Règles

- Criticité : 1 (critique), 2 (importante) ou 3 (secondaire).
- Le code d'un équipement est unique.
- Un équipement déjà archivé, ou qui a un OT ni clôturé ni annulé, ne peut pas être archivé.
- L'état suit les événements `ot-events` de Maintenance : `EN_PANNE` tant qu'un OT avec arrêt n'est ni terminé ni annulé, sinon `EN_SERVICE`. Un événement déjà traité est ignoré ; après 3 essais, un message en erreur part dans `ot-events.DLT`.
- Une pièce ne figure qu'une fois dans la nomenclature d'un équipement ; pour changer sa quantité, la retirer puis l'ajouter.
- `pieceId` désigne une pièce du Stock Service ; son existence n'est pas vérifiée ici.
- La criticité d'une pièce est la plus grave (le plus petit chiffre) des équipements non archivés qui la contiennent. Une pièce absente de toute nomenclature n'est pas renvoyée : le service appelant lui donne la criticité 3.
- Un nombre décimal est refusé là où un entier est attendu.
- Chaque création, modification, archivage, ajout et retrait de pièce est enregistré dans `historique_equipement` : action, utilisateur (identifiant Keycloak), date et, pour une pièce, son identifiant et sa quantité.

| Code d'erreur | Statut | Cas |
| --- | --- | --- |
| `VALIDATION_ECHOUEE` | 400 | Champ manquant ou invalide, message par champ dans `details` |
| `ACCES_REFUSE` | 403 | Rôle insuffisant |
| `EQUIPEMENT_INTROUVABLE`, `ATELIER_INTROUVABLE`, `LIGNE_NOMENCLATURE_INTROUVABLE` | 404 | Identifiant inconnu |
| `CODE_EQUIPEMENT_DEJA_UTILISE` | 409 | Code porté par un autre équipement |
| `EQUIPEMENT_ARCHIVE` | 409 | Équipement déjà archivé |
| `EQUIPEMENT_OT_EN_COURS` | 409 | Archivage d'un équipement qui a un OT ouvert |
| `PIECE_DEJA_DANS_NOMENCLATURE` | 409 | Pièce déjà présente dans la nomenclature de l'équipement |

## Base de données

Les tables sont créées au démarrage par les migrations Flyway (`src/main/resources/db/migration`) ; Hibernate vérifie seulement qu'elles correspondent aux entités. Une migration déjà fusionnée ne se modifie pas : ajouter un fichier `V<n>__<description>.sql`. La migration `V2` insère quatre ateliers fictifs.

## Tests

```bash
./mvnw -pl services/equipement-service test
```

Tests unitaires des règles et tests des API avec des jetons simulés, sur une base H2 en mémoire : ni Docker ni autre service n'est nécessaire.
