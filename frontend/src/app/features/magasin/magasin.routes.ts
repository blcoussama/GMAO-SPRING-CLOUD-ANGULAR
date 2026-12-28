import { Routes } from '@angular/router';
import { ecran } from '../../core/navigation/ecran';

export const MAGASIN_ROUTES: Routes = [
  ecran(
    'magasin/stock',
    {
      titre: 'Stock et catalogue',
      menu: { rubrique: 'Magasin', icone: 'inventory_2' },
    },
    () => import('./stock').then((m) => m.StockCatalogue),
  ),
  ecran('magasin/pieces/:id', { titre: 'Fiche pièce' }, () =>
    import('./fiche-piece').then((m) => m.FichePiece),
  ),
  ecran(
    'magasin/reservations',
    {
      titre: 'Réservations à préparer',
      roles: ['MAGASINIER', 'ADMIN'],
      menu: { rubrique: 'Magasin', icone: 'pending_actions' },
    },
    () => import('./reservations').then((m) => m.ReservationsAPreparer),
  ),
  ecran(
    'magasin/mouvements',
    {
      titre: 'Mouvements',
      roles: ['MAGASINIER', 'ADMIN'],
      menu: { rubrique: 'Magasin', icone: 'swap_horiz' },
    },
    () => import('./mouvements').then((m) => m.Mouvements),
  ),
];
