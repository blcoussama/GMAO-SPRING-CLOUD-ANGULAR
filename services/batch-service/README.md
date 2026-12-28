# Batch Service

Calcul mensuel : classification ABC, seuils min et max, pièces dormantes. Port **8085**, base PostgreSQL `batch_db`. Sa configuration est servie par Config Server (`batch-service.yml` et `application.yml`).

## API

Appelées via la Gateway (`http://localhost:8080`), avec un jeton Keycloak. Contrat complet : [`docs/contrats/openapi/batch-service.yaml`](../../docs/contrats/openapi/batch-service.yaml).

| Méthode et chemin | Rôles | Effet |
| --- | --- | --- |
| `POST /api/batch/calcul-mensuel/lancer` | `ADMIN` | Lance le calcul ; réponse immédiate |
| `GET /api/batch/executions` | `ADMIN` | Exécutions, avec le bilan de chaque job |
| `GET /api/batch/parametres` | `RESP_MAINTENANCE`, `MAGASINIER`, `ADMIN` | Paramètres de calcul |
| `PUT /api/batch/parametres` | `ADMIN` | Modification, tout ou rien |
| `GET /internal/parametres` | Les mêmes, et `SERVICE` | Paramètres lus par Maintenance ; jamais routé par la Gateway |

## Déroulement

Le 1er du mois à 02:00 (paramètre `calcul.cron`, heure du Maroc) ou à la demande, sur les 12 mois terminés :

1. Copie des pièces (Stock) et de leur criticité (Equipement).
2. `classificationAbcJob` : valeur consommée, pourcentage cumulé, classe A, B ou C.
3. `recalculSeuilsJob` : seuils d'après la consommation, sa variation, le délai de livraison et la matrice criticité × ABC. Moins de 3 mois d'historique : seuils inchangés.
4. `piecesDormantesJob` : active, rotation lente, dormante ou stock stratégique.
5. Envoi au Stock Service en une fois, seulement si tout a réussi. Sinon, les anciens seuils restent et l'administrateur est prévenu.

Les formules sont dans le paquet `calcul`, testées avec des exemples chiffrés. Les jobs traitent les pièces par lots de 100 ; une pièce en erreur est ignorée, 10 au plus par job. Une seule exécution à la fois.

L'historique de consommation vient du topic Kafka `stock-mouvements` : sorties pour OT moins retours.

## Tests

```bash
./mvnw -pl services/batch-service test
```
