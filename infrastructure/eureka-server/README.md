# Eureka Server

Annuaire des services. Port **8761**. Sa configuration est servie par Config Server (`eureka-server.yml`).

## Lancement

Depuis la racine du dépôt, après Config Server :

```bash
./mvnw -pl infrastructure/eureka-server spring-boot:run
```

## Console et endpoints

| Adresse | Rôle |
| --- | --- |
| http://localhost:8761 | Console : instances enregistrées et leur état |
| `GET /eureka/apps` | Annuaire complet |
| `GET /actuator/health`, `GET /actuator/info` | État de santé, informations |

## Fonctionnement

- La Gateway et les services s'enregistrent sous leur nom (`stock-service`, `api-gateway`…) et envoient un battement de cœur toutes les 30 secondes.
- Le statut d'une instance suit son `/actuator/health` : juste après le démarrage, elle apparaît `DOWN` pendant 30 à 60 secondes, le temps que son état soit transmis.
- L'auto-préservation est désactivée : une instance arrêtée est retirée après environ 90 secondes sans battement de cœur. Le bandeau rouge de la console le signale, c'est normal.
