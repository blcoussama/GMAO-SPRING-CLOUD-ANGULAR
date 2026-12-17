# GMAO intégrée au magasin de pièces de rechange

Application de gestion de la maintenance (GMAO) reliée au magasin de pièces de rechange d'une usine.
Objectif : réduire le temps d'arrêt des machines passé à attendre des pièces, sans stocker de pièces inutiles.

## Fonctionnalités

- Chaque panne crée un **ordre de travail** qui suit la réparation du début à la fin.
- Les pièces nécessaires sont **réservées au magasin** dès que le technicien les demande.
- Si une pièce manque, une **demande d'achat** est lancée automatiquement.
- **Chaque mois**, les seuils de stock sont recalculés d'après la consommation réelle, et les pièces dormantes sont signalées.
- Des **tableaux de bord** mesurent le temps d'arrêt, dont le temps perdu à attendre des pièces.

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

## Équipe

- Belcadi Oussama
- Sbai Fahd
- El Ouahabi Karim

Projet de fin de module JEE – Spring Cloud – Angular.

## Licence

MIT — voir [LICENSE](LICENSE).
