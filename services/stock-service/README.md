# Stock Service

Catalogue des pièces de rechange, stock du magasin, mouvements et décisions sur les pièces dormantes. Port **8083**, base PostgreSQL `stock_db`. Sa configuration est servie par Config Server (`stock-service.yml` et `application.yml`).

## Lancement

Depuis la racine du dépôt, après Config Server et Eureka, avec PostgreSQL et Keycloak démarrés (`infrastructure/docker`). Les identifiants de la base sont lus dans `DB_USERNAME` et `DB_PASSWORD`, ici à partir du fichier `.env` :

```bash
( set -a; . infrastructure/docker/.env; set +a
  DB_USERNAME="$POSTGRES_USER" DB_PASSWORD="$POSTGRES_PASSWORD" \
  ./mvnw -pl services/stock-service spring-boot:run )
```

Une valeur de `.env` qui contient un espace doit être entre guillemets simples. Après le démarrage, la Gateway peut répondre 503 pendant une à deux minutes, le temps de trouver le service dans Eureka.

## API

Appelées via la Gateway (`http://localhost:8080`), avec un jeton Keycloak. Contrat complet : [`docs/contrats/openapi/stock-service.yaml`](../../docs/contrats/openapi/stock-service.yaml).

| Méthode et chemin | Rôles | Effet |
| --- | --- | --- |
| `GET /api/pieces` | Tous, et `SERVICE` | Liste paginée des pièces et de leur stock, triée par référence |
| `GET /api/pieces/{id}` | Tous | Fiche d'une pièce |
| `POST /api/pieces` | `MAGASINIER`, `ADMIN` | Création, avec un stock à 0 et un emplacement |
| `PUT /api/pieces/{id}` | `MAGASINIER`, `ADMIN` | Modification du catalogue ; les seuils et les quantités ne changent pas |
| `PUT /api/pieces/{id}/seuils` | `MAGASINIER`, `ADMIN` | Seuils min et max saisis à la main, et verrouillage |
| `POST /api/pieces/{id}/decision-dormance` | `MAGASINIER`, `ADMIN` | Décision sur une pièce dormante |
| `GET /api/mouvements` | Tous | Historique paginé, du plus récent au plus ancien |
| `POST /api/mouvements` | `MAGASINIER`, `ADMIN` | Retour, correction d'inventaire, retour fournisseur ou mise au rebut |
| `GET /api/reservations` | Tous | Réservations, OT le plus prioritaire d'abord |
| `POST /api/reservations/{id}/sorties` | `MAGASINIER`, `ADMIN` | Remise de pièces au technicien |
| `POST /api/reservations/{id}/transfert` | `MAGASINIER`, `ADMIN` | Quantité déplacée vers un OT plus prioritaire |
| `POST /internal/reservations` | Tous, et `SERVICE` | Réservation demandée par Maintenance ; jamais routé par la Gateway |
| `PUT /internal/pieces/parametres` | `ADMIN` (compte de service `gmao-batch`) | Résultats du calcul mensuel, tout ou rien ; jamais routé par la Gateway |

Paramètres facultatifs, en plus de `page` (à partir de 0) et `size` (20 par défaut, 1000 au plus) :

- pièces : `recherche` (référence et désignation, sans tenir compte des majuscules), `classeAbc`, `criticite`, `sousSeuilMin`, `etatDormance`, `ids` (répété) ;
- réservations : `otId`, `pieceId`, `statut` (répété), `aPreparer` ;
- mouvements : `pieceId`, `otId`, `type` (répété), `debut` et `fin` (jours entiers à l'heure du Maroc, inclus tous les deux).

## Règles

- Disponible = stock physique − quantité réservée. Le stock physique n'est jamais négatif et ne change que par un mouvement.
- Un motif est obligatoire pour chaque mouvement saisi et chaque décision.

| Mouvement | Champs | Limite |
| --- | --- | --- |
| `RETOUR` | `quantite`, `otId` | Sorties de la pièce pour l'OT, moins les retours déjà faits |
| `CORRECTION_INVENTAIRE` | `quantitePhysiqueComptee` | Différente du stock actuel, qu'elle remplace |
| `RETOUR_FOURNISSEUR`, `MISE_AU_REBUT` | `quantite` | Disponible |

- Une demande réserve ce qui est disponible ; le reste est manquant et la réservation est `PARTIELLE`. Renvoyée avec le même `demandeId`, elle ne réserve rien de plus.
- Une sortie au-delà du réservé exige un motif et se limite au disponible : une pièce réservée pour un autre OT n'est jamais prise.
- Un transfert va toujours vers un OT plus prioritaire qui attend la même pièce.
- Une correction d'inventaire sous la quantité réservée réduit les réservations des OT les moins prioritaires, les plus récentes d'abord.
- Du stock redevient disponible (réception, retour, réservation libérée, inventaire) : les OT en attente sont servis aussitôt, priorité 1 d'abord, puis la demande la plus ancienne.
- Une alerte part quand disponible + en commande − manquant ≤ seuil min, sauf si la quantité proposée est nulle. Elle est urgente quand un OT est bloqué. Après le rejet d'une demande d'achat, plus d'alerte avant le prochain mouvement de la pièce.
- Une décision ne porte que sur une pièce `DORMANTE`. `NE_PLUS_RACHETER` met les seuils à 0 et les verrouille ; `RETOUR_FOURNISSEUR` et `MISE_AU_REBUT` créent le mouvement du même type.
- Chaque mouvement et chaque décision garde son auteur (identifiant Keycloak) et sa date. Ils ne sont jamais modifiés ni supprimés.
- Deux saisies simultanées sur la même pièce : la seconde est relancée automatiquement avec le stock à jour.

| Code d'erreur | Statut | Cas |
| --- | --- | --- |
| `VALIDATION_ECHOUEE` | 400 | Champ manquant ou invalide, message par champ dans `details` |
| `TYPE_MOUVEMENT_INTERDIT` | 400 | `ENTREE` ou `SORTIE_OT` saisie à la main |
| `MOTIF_OBLIGATOIRE` | 400 | Sortie au-delà du réservé sans motif |
| `SEUILS_INCOHERENTS` | 400 | Seuil min supérieur au seuil max |
| `QUANTITE_OBLIGATOIRE` | 400 | Décision de retour ou de rebut sans quantité |
| `ACCES_REFUSE` | 403 | Rôle insuffisant |
| `PIECE_INTROUVABLE`, `RESERVATION_INTROUVABLE` | 404 | Identifiant inconnu |
| `REFERENCE_DEJA_UTILISEE` | 409 | Référence portée par une autre pièce |
| `STOCK_INSUFFISANT` | 409 | Quantité supérieure au disponible |
| `RETOUR_SUPERIEUR_AUX_SORTIES` | 409 | Retour supérieur à ce qui reste à rendre pour l'OT |
| `RESERVATION_NON_ACTIVE`, `PIECES_DIFFERENTES`, `TRANSFERT_NON_PRIORITAIRE`, `QUANTITE_TRANSFERT_INVALIDE` | 409 | Transfert ou sortie impossible |
| `PIECE_NON_DORMANTE` | 409 | Décision sur une pièce qui n'est pas dormante |

## Événements Kafka

| Topic | Sens | Contenu |
| --- | --- | --- |
| `reservation-events` | Publié | Réservations d'un OT complètes, partielles ou transférées |
| `stock-mouvements` | Publié | Chaque mouvement de stock |
| `reappro-alertes` | Publié | Alertes de réapprovisionnement |
| `ot-events` | Lu | Clôture ou annulation : réservations libérées ; priorité tenue à jour |
| `achat-events` | Lu | Quantité en commande, entrée en stock à la réception |

Un événement est publié après la validation de la transaction, et traité une seule fois (`evenement_traite`). Après 3 essais, un message en erreur part dans `<topic>.DLT`.

Le magasinier est prévenu des pièces à préparer par une demande de notification (RabbitMQ, exchange `notifications`).

## Base de données

Les tables sont créées au démarrage par les migrations Flyway (`src/main/resources/db/migration`) ; Hibernate vérifie seulement qu'elles correspondent aux entités. Une migration déjà fusionnée ne se modifie pas : ajouter un fichier `V<n>__<description>.sql`. Aucune pièce n'est insérée au départ.

## Tests

```bash
./mvnw -pl services/stock-service test
```

Tests unitaires des règles, tests des API avec des jetons simulés et test de saisies simultanées, sur une base H2 en mémoire : ni Docker ni autre service n'est nécessaire.
