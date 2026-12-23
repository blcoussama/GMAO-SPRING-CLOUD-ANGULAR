import { Routes } from '@angular/router';
import { ecran } from '../../core/navigation/ecran';

export const MAGASIN_ROUTES: Routes = [
  ecran('magasin/stock', {
    titre: 'Stock et catalogue',
    menu: { rubrique: 'Magasin', icone: 'inventory_2' },
  }),
  ecran('magasin/pieces/:id', { titre: 'Fiche pièce' }),
  ecran('magasin/reservations', {
    titre: 'Réservations à préparer',
    roles: ['MAGASINIER', 'ADMIN'],
    menu: { rubrique: 'Magasin', icone: 'pending_actions' },
  }),
  ecran('magasin/mouvements', {
    titre: 'Mouvements',
    roles: ['MAGASINIER', 'ADMIN'],
    menu: { rubrique: 'Magasin', icone: 'swap_horiz' },
  }),
];
