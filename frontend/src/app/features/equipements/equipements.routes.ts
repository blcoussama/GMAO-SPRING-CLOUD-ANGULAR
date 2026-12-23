import { Routes } from '@angular/router';
import { ecran } from '../../core/navigation/ecran';

export const EQUIPEMENTS_ROUTES: Routes = [
  ecran('equipements', {
    titre: 'Équipements',
    menu: { rubrique: 'Équipements', icone: 'precision_manufacturing' },
  }),
  ecran('equipements/:id', { titre: 'Fiche équipement' }),
];
