import { Route } from '@angular/router';
import { Role } from '../core/auth/roles';
import { DonneesEcran, RUBRIQUES, Rubrique } from '../core/navigation/ecran';

export interface EntreeMenu {
  libelle: string;
  icone: string;
  lien: string;
}

export interface RubriqueMenu {
  rubrique: Rubrique;
  entrees: EntreeMenu[];
}

/**
 * Menu de l'utilisateur : les écrans qui ont une entrée de menu et que ses rôles
 * autorisent, groupés par rubrique ; une rubrique sans écran autorisé n'apparaît pas.
 */
export function construireMenu(routes: readonly Route[], roles: readonly Role[]): RubriqueMenu[] {
  const entrees = routes.flatMap((route) => {
    const donnees = route.data as DonneesEcran | undefined;
    const autorise = !donnees?.roles || donnees.roles.some((role) => roles.includes(role));
    return donnees?.menu && autorise
      ? [
          {
            rubrique: donnees.menu.rubrique,
            libelle: donnees.titre,
            icone: donnees.menu.icone,
            lien: `/${route.path}`,
          },
        ]
      : [];
  });
  return RUBRIQUES.map((rubrique) => ({
    rubrique,
    entrees: entrees
      .filter((entree) => entree.rubrique === rubrique)
      .map(({ libelle, icone, lien }) => ({ libelle, icone, lien })),
  })).filter((rubrique) => rubrique.entrees.length > 0);
}
