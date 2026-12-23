import { Route } from '@angular/router';
import { Role } from '../auth/roles';

/** Rubriques du menu, dans l'ordre d'affichage. */
export const RUBRIQUES = [
  'Accueil',
  'Équipements',
  'Maintenance',
  'Magasin',
  'Achats',
  'Analyse',
  'Administration',
] as const;
export type Rubrique = (typeof RUBRIQUES)[number];

/** Données d'une route d'écran : lues par le roleGuard (roles), le menu (menu) et l'écran (titre). */
export type DonneesEcran = {
  titre: string;
  /** Rôles autorisés ; absent : tout utilisateur connecté. */
  roles?: readonly Role[];
  /** Entrée du menu ; absente : écran ouvert seulement par un lien (fiche, détail). */
  menu?: { rubrique: Rubrique; icone: string };
};

const chargerAVenir = () => import('../../shared/pages/a-venir').then((m) => m.AVenir);

/** Déclare la route d'un écran ; tant que l'écran n'est pas développé, il affiche « À venir ». */
export function ecran(
  path: string,
  donnees: DonneesEcran,
  loadComponent: Route['loadComponent'] = chargerAVenir,
): Route {
  return { path, title: `${donnees.titre} – GMAO`, loadComponent, data: donnees };
}
