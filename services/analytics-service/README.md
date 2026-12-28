# Analytics Service

Indicateurs de temps d'arrêt et de stock. Port **8086**, base PostgreSQL `analytics_db`. Sa configuration est servie par Config Server (`analytics-service.yml` et `application.yml`).

## API

Appelées via la Gateway (`http://localhost:8080`), avec un jeton Keycloak. Contrat complet : [`docs/contrats/openapi/analytics-service.yaml`](../../docs/contrats/openapi/analytics-service.yaml).

| Méthode et chemin | Rôles | Contenu |
| --- | --- | --- |
| `GET /api/analytics/temps-arret` | `TECHNICIEN` (ses OT), `RESP_MAINTENANCE`, `ADMIN` | Temps d'arrêt par étape, part d'attente de pièce, MTTR, MTBF ; par équipement, atelier, mois, trimestre ou année |
| `GET /api/analytics/temps-arret/export?format=CSV\|PDF` | Comme la lecture | Mêmes filtres et mêmes valeurs, dans un fichier ; durées en heures |
| `GET /api/analytics/stock` | `MAGASINIER`, `RESP_MAINTENANCE`, `ADMIN` | Valeur du stock, valeur immobilisée, ruptures, taux de service, matrice criticité × ABC, évolution par mois |
| `GET /api/analytics/stock/export?format=CSV\|PDF` | Comme la lecture | Synthèse, évolution par mois et matrice, dans un fichier |

## Données

- Les événements `ot-events`, `reservation-events`, `stock-mouvements`, `reappro-alertes` et `achat-events` sont transformés en faits (`fait_temps_arret`, `fait_stock`, `fait_achat`). Un événement est traité une seule fois ; après 3 essais, il part dans `<topic>.DLT`.
- Seules les pannes avec arrêt d'OT non annulés comptent. Le total est toujours la somme des quatre étapes : prise en charge, diagnostic, attente de pièce, réparation.
- Les libellés, les ateliers et le stock sont lus dans Equipement et Stock avec le compte de service `gmao-analytics`. S'ils ne répondent pas, les dernières valeurs connues sont utilisées (`donneesAJour = false` pour le stock).

## Tests

```bash
./mvnw -pl services/analytics-service test
```
