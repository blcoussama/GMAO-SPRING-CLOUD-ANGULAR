import { Routes } from '@angular/router';
import { ecran } from '../../core/navigation/ecran';

export const NOTIFICATIONS_ROUTES: Routes = [
  ecran(
    'notifications',
    {
      titre: 'Notifications',
      menu: { rubrique: 'Accueil', icone: 'notifications' },
    },
    () => import('./liste').then((m) => m.ListeNotifications),
  ),
];
