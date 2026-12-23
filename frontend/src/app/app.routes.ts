import { Routes } from '@angular/router';
import { roleGuard } from './core/auth/role.guard';
import { ACHATS_ROUTES } from './features/achats/achats.routes';
import { ADMIN_ROUTES } from './features/admin/admin.routes';
import { ANALYSE_ROUTES } from './features/analyse/analyse.routes';
import { EQUIPEMENTS_ROUTES } from './features/equipements/equipements.routes';
import { MAGASIN_ROUTES } from './features/magasin/magasin.routes';
import { MAINTENANCE_ROUTES } from './features/maintenance/maintenance.routes';
import { NOTIFICATIONS_ROUTES } from './features/notifications/notifications.routes';
import { MiseEnPage } from './layout/mise-en-page';

export const routes: Routes = [
  {
    path: '',
    component: MiseEnPage,
    canActivateChild: [roleGuard], // contrôle chaque écran enfant
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'tableau-de-bord' },
      ...EQUIPEMENTS_ROUTES,
      ...MAINTENANCE_ROUTES,
      ...MAGASIN_ROUTES,
      ...ACHATS_ROUTES,
      ...ANALYSE_ROUTES,
      ...NOTIFICATIONS_ROUTES,
      ...ADMIN_ROUTES,
      {
        path: 'acces-refuse',
        title: 'Accès refusé – GMAO',
        loadComponent: () => import('./shared/pages/acces-refuse').then((m) => m.AccesRefuse),
      },
      { path: '**', redirectTo: 'tableau-de-bord' }, // adresse inconnue
    ],
  },
];
