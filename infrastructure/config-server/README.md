# Config Server

Configuration centralisée de tous les services (Spring Cloud Config, mode native). Port **8888**.

## Lancement

Depuis la racine du dépôt, avant Eureka et les services :

```bash
./mvnw -pl infrastructure/config-server spring-boot:run
```

## Fichiers de configuration

Dans `src/main/resources/config/`, embarqués dans le jar :

| Fichier | Contenu |
| --- | --- |
| `application.yml` | Commun à tous : adresse d'Eureka, Actuator, traçage, hôtes de l'infrastructure (`gmao.hosts.*`) |
| `application-docker.yml` | Profil `docker` : noms des conteneurs (`postgres`, `eureka-server`) |
| `<application>.yml` | Une application : port, base de données |

Un service reçoit `application.yml`, puis son propre fichier, puis `application-docker.yml` s'il tourne avec le profil `docker`. Les références `${…}` sont résolues par le service à partir de ses variables d'environnement : aucun secret n'est écrit dans ces fichiers.

## Endpoints

| Endpoint | Rôle |
| --- | --- |
| `GET /{application}/{profil}` | Configuration servie, par exemple `/stock-service/default` ou `/stock-service/docker` |
| `GET /actuator/health`, `GET /actuator/info` | État de santé, informations |
