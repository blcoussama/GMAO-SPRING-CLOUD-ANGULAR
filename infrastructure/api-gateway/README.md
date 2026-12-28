# API Gateway

Point d'entrée unique de l'interface Angular. Port **8080**. Sa configuration (routes, vérification des jetons, origine CORS) est servie par Config Server (`api-gateway.yml` et `application.yml`).

## Lancement

Depuis la racine du dépôt, après Config Server et Eureka, avec Keycloak démarré (`infrastructure/docker`) :

```bash
./mvnw -pl infrastructure/api-gateway spring-boot:run
```

## Routes

Le chemin est transmis tel quel au service, trouvé dans Eureka (`lb://<service>`).

| Chemins | Service |
| --- | --- |
| `/api/equipements/**`, `/api/ateliers/**` | `equipement-service` |
| `/api/pannes/**`, `/api/ot/**`, `/api/techniciens/**` | `maintenance-service` |
| `/api/pieces/**`, `/api/reservations/**`, `/api/mouvements/**` | `stock-service` |
| `/api/demandes-achat/**`, `/api/fournisseurs/**`, `/api/commandes/**` | `achat-service` |
| `/api/batch/**` | `batch-service` |
| `/api/analytics/**` | `analytics-service` |
| `/api/notifications/**` ; WebSocket `/ws/notifications` | `notification-service` |

Les chemins `/internal/**`, appelés directement d'un service à l'autre, ne sont jamais routés. Si le service visé est arrêté ou injoignable, la Gateway répond 503.

## Documentation des API

**http://localhost:8080/swagger-ui.html** : Swagger UI, un contrat par service (choix en haut à droite). Les contrats affichés sont ceux de [`docs/contrats/openapi`](../../docs/contrats/openapi), embarqués à la compilation. Pour essayer un appel : bouton *Authorize*, puis coller un jeton (voir plus bas). Les chemins `/internal/**` y sont décrits mais ne passent pas par la Gateway.

## Sécurité

- Chaque requête doit porter un jeton Keycloak du realm `gmao` : `Authorization: Bearer <jeton>`. Sans jeton, ou avec un jeton invalide ou expiré : **401**.
- La Gateway vérifie la signature (clés publiques de Keycloak), l'émetteur (`http://localhost:8180/realms/gmao`) et l'expiration. Les rôles sont contrôlés par chaque service, qui revérifie le jeton.
- Ouverts sans jeton : la documentation des API, `/actuator/health`, `/actuator/info`, et l'ouverture du WebSocket `/ws/notifications` (le navigateur ne peut pas y joindre d'en-tête : le jeton est envoyé dans la trame STOMP `CONNECT` et vérifié par `notification-service`).
- CORS : seule l'origine `http://localhost:4200` est autorisée (méthodes GET, POST, PUT, PATCH, DELETE ; en-têtes `Authorization` et `Content-Type`).

## Tester avec un jeton

Obtenir un jeton d'utilisateur comme indiqué dans le README racine (« Keycloak : realm `gmao` », jeton de test d'un utilisateur). Il est valable 5 minutes.

```bash
JETON='<jeton copié>'

# Sans jeton : 401
curl -i http://localhost:8080/api/pieces

# Avec jeton : transmis à stock-service
curl -i -H "Authorization: Bearer $JETON" http://localhost:8080/api/pieces

# Requête préliminaire CORS du front : 200 avec Access-Control-Allow-Origin
curl -i -X OPTIONS http://localhost:8080/api/pieces \
  -H "Origin: http://localhost:4200" -H "Access-Control-Request-Method: GET"
```
