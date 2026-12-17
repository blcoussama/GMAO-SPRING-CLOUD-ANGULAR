# GMAO industrielle — maintenance et pièces de rechange

Plateforme de **gestion de la maintenance assistée par ordinateur (GMAO)** pour un site industriel, qui relie la maintenance des équipements de production au magasin de pièces de rechange.

## Le problème

Quand une machine de production tombe en panne, chaque heure d'arrêt est de la production perdue. Une grande partie de ce temps est souvent passée à **attendre une pièce** : elle n'est pas en stock, ou elle a été commandée trop tard. À l'inverse, le magasin immobilise de l'argent dans des pièces qui ne servent jamais.

Dans le scénario de démonstration, **93 % des 53 h d'arrêt** d'une pompe critique viennent de l'attente d'un seul roulement. L'application rend ce temps visible, puis ajuste le stock pour qu'il ne se reproduise pas.

## Fonctionnalités

- **Ordres de travail (OT)** : une panne déclarée crée l'OT, avec une priorité tirée de la **criticité** de l'équipement. Chaque étape est tracée (qui, quand), du diagnostic à la clôture.
- **Stock de pièces de rechange** : réservation des pièces dès le diagnostic, sorties et retours, alerte au **point de commande**.
- **Achats** : demande d'achat créée automatiquement (urgente si un OT est bloqué), validation, commande fournisseur, réception.
- **Optimisation mensuelle du stock** (Spring Batch) : **classification ABC**, recalcul des seuils min/max d'après la consommation réelle et la criticité, détection des **pièces dormantes** (stock immobilisé).
- **Indicateurs de performance** : temps d'arrêt décomposé (prise en charge, diagnostic, attente de pièce, réparation), **MTTR**, **MTBF**, taux de service, ruptures, valeur du stock.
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

Java 21 · Spring Boot 3 · Spring Cloud · Spring Batch · PostgreSQL · Kafka · RabbitMQ · Keycloak · Angular · Docker

## Licence

MIT — voir [LICENSE](LICENSE).
