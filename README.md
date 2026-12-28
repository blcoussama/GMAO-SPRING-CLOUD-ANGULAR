# GMAO industrielle — maintenance et pièces de rechange

[![CI](https://github.com/blcoussama/GMAO-SPRING-CLOUD-ANGULAR/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/blcoussama/GMAO-SPRING-CLOUD-ANGULAR/actions/workflows/ci.yml)

Plateforme de **gestion de la maintenance assistée par ordinateur (GMAO)** pour un site industriel, qui relie la maintenance des équipements de production au magasin de pièces de rechange.

## Le problème

Quand une machine de production tombe en panne, chaque heure d'arrêt est de la production perdue. Une grande partie de ce temps est souvent passée à **attendre une pièce** : elle n'est pas en stock, ou elle a été commandée trop tard. À l'inverse, le magasin immobilise de l'argent dans des pièces qui ne servent jamais.

Dans le scénario de démonstration, **93 % des 53 h d'arrêt** d'une pompe critique viennent de l'attente d'un seul roulement. L'application rend ce temps visible, puis ajuste le stock pour qu'il ne se reproduise pas.

## Fonctionnalités

- **Ordres de travail (OT)** : une panne déclarée crée l'OT, avec une priorité tirée de la **criticité** de l'équipement. Chaque étape est tracée (qui, quand), du diagnostic à la clôture.
- **Maintenance préventive** : intervention planifiée avant la panne, avec ses pièces réservées à l'avance.
- **Stock de pièces de rechange** : réservation des pièces dès le diagnostic, sorties et retours, alerte au **point de commande**.
- **Achats** : demande d'achat créée automatiquement (urgente si un OT est bloqué), validation, commande fournisseur, réception.
- **Optimisation mensuelle du stock** (Spring Batch) : **classification ABC**, recalcul des seuils min/max d'après la consommation réelle et la criticité, détection des **pièces dormantes** (stock immobilisé).
- **Indicateurs de performance** : temps d'arrêt décomposé (prise en charge, diagnostic, attente de pièce, réparation), **MTTR**, **MTBF**, taux de service, ruptures, valeur du stock ; export en **CSV** et en **PDF**.
- **Quatre rôles** : technicien, responsable maintenance, magasinier, administrateur.

## Architecture

Microservices **Spring Boot / Spring Cloud** et interface **Angular**.

| Composant | Rôle |
| --- | --- |
| Config Server, Eureka, API Gateway | Configuration centralisée, découverte des services, point d'entrée unique |
| Equipement, Maintenance, Stock, Achat | Services métier (une base PostgreSQL par service) |
| Batch | Recalcul mensuel des seuils de stock (Spring Batch) |
| Analytics, Notification | Indicateurs et alertes (e-mail, temps réel) |
| Frontend | Interface Angular |

Échanges : REST (OpenFeign + Resilience4j), événements **Kafka**, files **RabbitMQ**. Sécurité : **Keycloak** (OAuth2 / JWT).

## Stack

Java 21 · Spring Boot 4.1 · Spring Cloud 2025.1 · Spring Batch · PostgreSQL · Kafka · RabbitMQ · Keycloak · Angular · Docker

## Structure du dépôt

```
infrastructure/
  config-server/          Configuration centralisée            (port 8888)
  eureka-server/          Annuaire des services                (port 8761)
  api-gateway/            Point d'entrée unique                (port 8080)
  docker/                 Application complète, données de démonstration, recette (Docker Compose)
services/
  equipement-service/     Équipements, criticité, nomenclature (port 8081)
  maintenance-service/    Pannes et ordres de travail          (port 8082)
  stock-service/          Stock, réservations, mouvements      (port 8083)
  achat-service/          Demandes d'achat, commandes          (port 8084)
  batch-service/          Calcul mensuel des seuils            (port 8085)
  analytics-service/      Indicateurs                          (port 8086)
  notification-service/   Notifications                        (port 8087)
frontend/                 Interface Angular                    (port 4200)
docs/
  contrats/               Contrats d'API (OpenAPI) et d'événements (JSON Schema)
```

## Démarrage rapide

**Prérequis** : Docker avec Docker Compose v2, environ 8 Go de mémoire libre, et les ports 4200, 5432, 8080 à 8087, 8180, 8761 et 8888 libres. Ni Java ni Node.js ne sont nécessaires.

Première fois : créer le fichier des variables, puis y remplacer chaque `changer-moi` (ce fichier `.env` n'est jamais versionné) :

```bash
cd infrastructure/docker
cp .env.example .env
```

Démarrer toute l'application, puis charger une année d'activité fictive :

```bash
docker compose up -d --build --wait             # la première construction dure plusieurs minutes
docker compose run --rm --build donnees-demo    # une seule fois ; sans effet si les données sont déjà là
```

| Adresse | Contenu |
| --- | --- |
| http://localhost:4200 | **L'application** : comptes `technicien`, `responsable`, `magasinier` et `admin` (mots de passe dans `.env`) |
| http://localhost:8080/swagger-ui.html | Documentation des API |
| http://localhost:8025 | E-mails envoyés par l'application (boîte de test) |
| http://localhost:8761 | Services en marche (Eureka) |
| http://localhost:8090 | Événements Kafka |

### Jeu de démonstration

50 équipements, près de 200 pièces, 8 fournisseurs et environ un an de pannes, d'entretiens préventifs, de sorties, de ruptures et de commandes, avec les mêmes identifiants dans toutes les bases. Les dates sont calculées par rapport au jour du chargement. Les derniers jours montrent chaque situation prévue : les 8 statuts d'un OT, les achats à valider, rejetés, en retard ou reçus en partie, les six types de mouvements, les pièces dormantes et leurs décisions, les notifications de chaque rôle. La pompe critique `P-102` est prête pour le scénario : il ne reste qu'un roulement `ROUL-6205` en stock, et elle en porte deux.

L'ordre conseillé :

1. Signaler une panne sur `P-102` et la traiter jusqu'à la clôture : rupture, achat, réception, réparation.
2. Lancer le calcul mensuel avec le compte `admin` : il classe les pièces, relève les seuils du roulement et repère les pièces dormantes.
3. Planifier un OT préventif sur `P-102` avec le compte `responsable`, pour éviter la panne suivante.
4. Ouvrir « Temps d'arrêt » et exporter le rapport en PDF.

### Vérifier l'installation

Deux scénarios automatiques jouent l'application de bout en bout, avec un compte par rôle. Ils créent leurs propres données, préfixées `RECETTE`.

```bash
docker compose run --rm recette    # de la panne à la clôture, achats, notifications, OT préventif, calcul mensuel, droits
recette/stock-arrete.sh            # arrête le Stock Service : le reste continue, puis les demandes repartent
```

## Développer un service

Pour travailler sur un service depuis l'IDE, seule l'infrastructure tourne dans Docker : PostgreSQL, Kafka, RabbitMQ et Keycloak.

Depuis `infrastructure/docker`, avec le fichier `.env` créé ci-dessus :

```bash
docker compose up -d postgres kafka kafka-ui rabbitmq keycloak mailpit
docker compose ps        # chaque conteneur doit passer à « healthy » (environ une minute)
docker compose down      # arrête les conteneurs ; les données sont conservées
docker compose down -v   # arrête et efface aussi les données (bases, topics, files)
```

| Composant | Adresse | Compte |
| --- | --- | --- |
| PostgreSQL | `localhost:5432` | `POSTGRES_USER` / `POSTGRES_PASSWORD` |
| Kafka | `localhost:9092` (`kafka:9092` depuis un conteneur) | — |
| Kafka UI | http://localhost:8090 | — |
| RabbitMQ | `localhost:5672`, console http://localhost:15672 | `RABBITMQ_USER` / `RABBITMQ_PASSWORD` |
| Keycloak | http://localhost:8180 | `KEYCLOAK_ADMIN_USER` / `KEYCLOAK_ADMIN_PASSWORD` |

PostgreSQL contient une base par service (`equipement_db`, `maintenance_db`, `stock_db`, `achat_db`, `batch_db`, `analytics_db`, `notification_db`) et `keycloak_db`. Elles sont créées par `postgres/init.sql` au premier démarrage, quand le volume de données est vide : après une modification de ce script, le rejouer avec `docker compose down -v` puis `docker compose up -d`. Pour lister les bases :

```bash
docker compose exec postgres sh -c 'psql -U "$POSTGRES_USER" -d postgres -c "\l"'
```

### Keycloak : realm `gmao`

Le realm `gmao` (`keycloak/realm-export.json`) est importé automatiquement au premier démarrage de Keycloak. Le fichier ne contient aucun secret : les secrets des clients, les mots de passe et les adresses e-mail des comptes de démonstration sont lus dans `.env`. L'import est ignoré si le realm existe déjà : après une modification du fichier, repartir de zéro avec `docker compose down -v` puis `docker compose up -d`.

| Compte de démonstration | Rôle | Variables (`.env`) |
| --- | --- | --- |
| `technicien` | `TECHNICIEN` | `DEMO_TECHNICIEN_PASSWORD`, `DEMO_TECHNICIEN_EMAIL` |
| `responsable` | `RESP_MAINTENANCE` | `DEMO_RESPONSABLE_PASSWORD`, `DEMO_RESPONSABLE_EMAIL` |
| `magasinier` | `MAGASINIER` | `DEMO_MAGASINIER_PASSWORD`, `DEMO_MAGASINIER_EMAIL` |
| `admin` | `ADMIN` | `DEMO_ADMIN_PASSWORD`, `DEMO_ADMIN_EMAIL` |

Le prénom et le nom affichés de chaque compte sont lus dans `DEMO_<ROLE>_FIRSTNAME` et `DEMO_<ROLE>_LASTNAME`.

Chaque compte peut se connecter sur http://localhost:8180/realms/gmao/account.

| Client | Type | Rôles |
| --- | --- | --- |
| `gmao-front` | Public, Authorization Code + PKCE, `http://localhost:4200` | Ceux de l'utilisateur connecté |
| `gmao-batch` | Confidentiel, client credentials (`GMAO_BATCH_CLIENT_SECRET`) | `ADMIN` |
| `gmao-maintenance` | Confidentiel, client credentials (`GMAO_MAINTENANCE_CLIENT_SECRET`) | `SERVICE`, lecture de l'annuaire (`view-users`) |
| `gmao-analytics` | Confidentiel, client credentials (`GMAO_ANALYTICS_CLIENT_SECRET`) | `SERVICE` |
| `gmao-notification` | Confidentiel, client credentials (`GMAO_NOTIFICATION_CLIENT_SECRET`) | Lecture de l'annuaire (`view-users`) |

Le jeton d'accès dure 5 minutes. Son émetteur (`iss`) est toujours `http://localhost:8180/realms/gmao`, que Keycloak soit joint par `localhost:8180` ou par `keycloak:8180` depuis un conteneur.

**Jeton de test d'un client de service**, depuis `infrastructure/docker` (nécessite `jq`) :

```bash
(
  set -a; source .env; set +a   # variables de .env, limitées à ce bloc
  curl -s http://localhost:8180/realms/gmao/protocol/openid-connect/token \
    -d grant_type=client_credentials \
    -d client_id=gmao-batch \
    -d client_secret="$GMAO_BATCH_CLIENT_SECRET" \
    | jq -r .access_token \
    | jq -R 'split(".")[1] | gsub("-";"+") | gsub("_";"/") | @base64d | fromjson | {iss, azp, realm_access, resource_access}'
)
```

**Jeton de test d'un utilisateur** : dans une fenêtre de navigation privée, ouvrir les outils de développement (F12, onglet *Réseau*), se connecter avec un compte de démonstration sur http://localhost:8180/realms/gmao/account, puis copier la valeur `access_token` dans la réponse de la requête `token`. L'écran *Evaluate* de la console d'administration (*Clients* → `gmao-front` → *Client scopes*) montre seulement le contenu d'un jeton, pas le jeton lui-même.

### Lancer les services sans Docker

**Prérequis** : Java 21. Maven n'est pas nécessaire : le Maven Wrapper (`./mvnw`) télécharge la bonne version.

Construire tous les modules :

```bash
./mvnw verify
```

Les services lisent leur configuration dans Config Server et s'enregistrent dans Eureka. Les lancer dans cet ordre, chacun dans son terminal, depuis la racine du dépôt :

```bash
./mvnw -pl infrastructure/config-server spring-boot:run   # 1. configuration centralisée
./mvnw -pl infrastructure/eureka-server spring-boot:run   # 2. annuaire des services
./mvnw -pl services/stock-service spring-boot:run         # 3. puis la Gateway et les services utiles
```

Un service qui a une base de données demande aussi `DB_USERNAME` et `DB_PASSWORD` : voir son README ([Equipement](services/equipement-service/README.md), [Stock](services/stock-service/README.md)).

Un service lancé sans Config Server s'arrête au démarrage. La configuration est dans `infrastructure/config-server/src/main/resources/config/` : `application.yml` (commun), un fichier par service et `application-docker.yml` (profil `docker`, noms des conteneurs). Elle ne contient aucun secret, seulement des références à des variables d'environnement (`${DB_PASSWORD}`).

| Adresse | Contenu |
| --- | --- |
| http://localhost:8888/stock-service/default | Configuration servie à un service (ici le stock, profil par défaut) |
| http://localhost:8761 | Console Eureka : services enregistrés et leur état |
| `http://localhost:8080/api/...` | API Gateway : point d'entrée de l'interface, jeton exigé (voir `infrastructure/api-gateway/README.md`) |
| `http://localhost:<port>/actuator/health` | État de santé d'un service (`/actuator/info` : son nom) |

Chaque ligne de journal liée à une requête porte son `traceId` et son `spanId`, pour suivre une même demande d'un service à l'autre.

Sous Windows, remplacer `./mvnw` par `mvnw.cmd`.

Interface : `cd frontend && npm ci && npm start`, puis http://localhost:4200 (voir [`frontend/README.md`](frontend/README.md)).

## Intégration continue

Le workflow GitHub Actions [`ci.yml`](.github/workflows/ci.yml) s'exécute à chaque Pull Request vers `main` et à chaque push sur `main`, avec deux jobs en parallèle :

- `build` : compile et teste tous les modules Maven (`./mvnw -B -ntp verify`, Java 21) ;
- `front` : installe, compile et teste l'interface Angular (`npm ci`, `ng build`, `ng test`, Node.js 24).

Il ne demande ni secret ni service externe : les tests démarrent sans Docker, Keycloak ni Config Server, et les polices de l'interface sont fournies par des paquets npm.

Les contrôles `build` et `front` sont exigés par la protection de `main` : une Pull Request n'est fusionnée que s'ils réussissent. En cas d'échec, les rapports de tests sont joints à l'exécution (artefact `rapports-tests`, gardé 7 jours, onglet *Actions* → l'exécution → *Artifacts*).

## Licence

MIT — voir [LICENSE](LICENSE).
