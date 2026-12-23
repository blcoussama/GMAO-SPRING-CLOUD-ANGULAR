import { Routes } from '@angular/router';
import { ecran } from '../../core/navigation/ecran';

export const ADMIN_ROUTES: Routes = [
  ecran('admin/calcul-mensuel', {
    titre: 'Calcul mensuel',
    roles: ['ADMIN'],
    menu: { rubrique: 'Administration', icone: 'event_repeat' },
  }),
  ecran('admin/parametres', {
    titre: 'Paramètres',
    roles: ['ADMIN'],
    menu: { rubrique: 'Administration', icone: 'settings' },
  }),
];
