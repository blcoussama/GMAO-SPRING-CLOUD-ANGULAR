# Interface GMAO (Angular)

Interface web de la GMAO : connexion Keycloak, menu et écrans selon le rôle de l'utilisateur.
Elle n'appelle que l'API Gateway (`http://localhost:8080/api/...`).

## Prérequis

- Node.js 24 (ou 22.22+) et npm 11
- L'infrastructure locale démarrée : Keycloak sur `http://localhost:8180` (realm `gmao`), puis
  Config Server, Eureka, la Gateway et les services utiles (voir le README à la racine du dépôt)

## Lancer l'interface

```bash
cd frontend
npm ci        # installe les dépendances exactes de package-lock.json
npm start     # serveur de développement sur http://localhost:4200
```

L'ouverture de http://localhost:4200 renvoie vers la page de connexion Keycloak.

Avec Docker, `docker compose up -d --build` (dossier `infrastructure/docker`) sert l'interface
compilée à la même adresse, par nginx.

| Commande | Effet |
| --- | --- |
| `npm start` | Serveur de développement, rechargé à chaque modification |
| `npm run build` | Build de production dans `dist/gmao-front/` |
| `npm test -- --watch=false` | Tests unitaires (Vitest, sans navigateur) |

## Comptes de démonstration

| Identifiant | Rôle | Menu |
| --- | --- | --- |
| `technicien` | Technicien | Signaler une panne, Mes OT, équipements et stock en lecture |
| `responsable` | Responsable maintenance | Tableau des OT, demandes d'achat en lecture, analyses |
| `magasinier` | Magasinier | Stock, réservations, mouvements, achats, analyse du stock, pièces dormantes |
| `admin` | Administrateur | Tous les écrans, plus le calcul mensuel et les paramètres |

Les mots de passe sont définis dans le fichier `.env` local de `infrastructure/docker`
(variables `DEMO_<ROLE>_PASSWORD`) : ils ne sont jamais écrits dans le dépôt.

## Organisation du code

| Dossier | Contenu |
| --- | --- |
| `src/app/core/auth` | Connexion Keycloak (PKCE), jeton ajouté aux seuls appels de la Gateway, `roleGuard`, rôles |
| `src/app/core/erreurs` | Messages en français pour les erreurs HTTP (service indisponible, accès refusé, session expirée) |
| `src/app/core/navigation` | Déclaration d'un écran : titre, rôles autorisés, entrée de menu |
| `src/app/layout` | En-tête (utilisateur, déconnexion) et menu latéral filtré par rôle |
| `src/app/core/api` | Appels à la Gateway : lectures suivies, actions, noms des équipements, pièces et fournisseurs |
| `src/app/core/notifications` | Notifications en temps réel (STOMP sur WebSocket) et compteur de la cloche |
| `src/app/shared` | Composants réutilisables : boîte de dialogue, pagination, badges, graphiques, état d'une lecture |
| `src/app/features/<domaine>` | Routes et écrans d'un domaine (équipements, maintenance, magasin, achats, analyse, notifications, administration) |

## Ajouter un écran

Chaque route est déclarée dans `features/<domaine>/<domaine>.routes.ts` avec ses rôles et son
entrée de menu ; le menu et le contrôle d'accès en sont déduits. Son composant, chargé à la
demande, est le troisième argument :

```ts
ecran('magasin/stock', { titre: 'Stock et catalogue', menu: { rubrique: 'Magasin', icone: 'inventory_2' } },
  () => import('./stock/stock').then((m) => m.Stock)),
```

Les données d'un écran sont lues par `lecture()` ou `lecturePage()` (`core/api`) et affichées dans
`<app-etat>`, qui gère le chargement, l'erreur et la liste vide. Le contenu se place dans un
`<ng-template>` : il n'est créé qu'une fois les données arrivées.

Le menu ne fait que masquer les écrans : chaque service vérifie lui-même le jeton et le rôle.
