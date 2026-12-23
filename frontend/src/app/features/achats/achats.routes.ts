import { Routes } from '@angular/router';
import { ecran } from '../../core/navigation/ecran';

export const ACHATS_ROUTES: Routes = [
  ecran('achats/demandes', {
    titre: "Demandes d'achat",
    roles: ['MAGASINIER', 'ADMIN', 'RESP_MAINTENANCE'], // RESP_MAINTENANCE : lecture seule
    menu: { rubrique: 'Achats', icone: 'request_quote' },
  }),
  ecran('achats/commandes', {
    titre: 'Commandes et réceptions',
    roles: ['MAGASINIER', 'ADMIN'],
    menu: { rubrique: 'Achats', icone: 'local_shipping' },
  }),
  ecran('achats/fournisseurs', {
    titre: 'Fournisseurs',
    roles: ['MAGASINIER', 'ADMIN'],
    menu: { rubrique: 'Achats', icone: 'storefront' },
  }),
];
