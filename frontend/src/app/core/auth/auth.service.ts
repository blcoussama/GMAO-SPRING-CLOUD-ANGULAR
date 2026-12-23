import { Injectable, inject } from '@angular/core';
import Keycloak from 'keycloak-js';
import { ROLES, Role } from './roles';

/** Utilisateur connecté, lu dans le jeton Keycloak. */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly keycloak = inject(Keycloak);

  /** Rôles de l'application (claim realm_access.roles), sans les rôles techniques de Keycloak. */
  roles(): Role[] {
    const rolesDuJeton = this.keycloak.tokenParsed?.realm_access?.roles ?? [];
    return ROLES.filter((role) => rolesDuJeton.includes(role));
  }

  /** Vrai si l'utilisateur a au moins un des rôles donnés. */
  aUnDesRoles(roles: readonly Role[]): boolean {
    const siens = this.roles();
    return roles.some((role) => siens.includes(role));
  }

  /** « Prénom Nom », ou l'identifiant de connexion si le nom est absent. */
  nomAffiche(): string {
    const jeton = this.keycloak.tokenParsed;
    const nom = [jeton?.['given_name'], jeton?.['family_name']].filter(Boolean).join(' ');
    return nom || jeton?.['preferred_username'] || '';
  }

  /** Ferme la session Keycloak puis revient sur l'application, qui redemande la connexion. */
  deconnecter(): Promise<void> {
    return this.keycloak.logout({ redirectUri: `${window.location.origin}/` });
  }

  /** Renvoie vers la page de connexion (session expirée). */
  reconnecter(): Promise<void> {
    return this.keycloak.login();
  }
}
