import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from './auth.service';
import { Role } from './roles';

/**
 * Autorise la route si l'utilisateur a l'un des rôles de `data.roles` (une route
 * sans `data.roles` est ouverte à tout utilisateur connecté) ; sinon, affiche la
 * page « Accès refusé ». Le contrôle définitif reste côté serveur.
 */
export const roleGuard: CanActivateFn = (route) => {
  const rolesAutorises = route.data['roles'] as readonly Role[] | undefined;
  if (!rolesAutorises || inject(AuthService).aUnDesRoles(rolesAutorises)) {
    return true;
  }
  return inject(Router).createUrlTree(['/acces-refuse']);
};
