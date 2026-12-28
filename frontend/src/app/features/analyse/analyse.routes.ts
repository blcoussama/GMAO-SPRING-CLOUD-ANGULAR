import { Routes } from '@angular/router';
import { ecran } from '../../core/navigation/ecran';

export const ANALYSE_ROUTES: Routes = [
  ecran(
    'tableau-de-bord',
    {
      titre: 'Tableau de bord', // contenu selon le rôle
      menu: { rubrique: 'Accueil', icone: 'dashboard' },
    },
    () => import('./tableau-de-bord').then((m) => m.TableauDeBord),
  ),
  ecran(
    'analyse/temps-arret',
    {
      titre: "Temps d'arrêt",
      roles: ['RESP_MAINTENANCE', 'ADMIN'],
      menu: { rubrique: 'Analyse', icone: 'timer' },
    },
    () => import('./temps-arret').then((m) => m.TempsArretEcran),
  ),
  ecran(
    'analyse/stock',
    {
      titre: 'Analyse du stock',
      roles: ['MAGASINIER', 'RESP_MAINTENANCE', 'ADMIN'],
      menu: { rubrique: 'Analyse', icone: 'grid_view' },
    },
    () => import('./stock').then((m) => m.AnalyseStock),
  ),
  ecran(
    'analyse/dormantes',
    {
      titre: 'Pièces dormantes',
      roles: ['MAGASINIER', 'ADMIN', 'RESP_MAINTENANCE'], // RESP_MAINTENANCE : lecture seule
      menu: { rubrique: 'Analyse', icone: 'hourglass_empty' },
    },
    () => import('./dormantes').then((m) => m.PiecesDormantes),
  ),
];
