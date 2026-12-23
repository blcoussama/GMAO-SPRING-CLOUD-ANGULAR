// Rôles du realm Keycloak `gmao` qu'une personne peut avoir (conception 9.1).
// Le rôle SERVICE, réservé aux comptes de service, n'apparaît jamais dans l'interface.
export const ROLES = ['TECHNICIEN', 'RESP_MAINTENANCE', 'MAGASINIER', 'ADMIN'] as const;
export type Role = (typeof ROLES)[number];

export const LIBELLES_ROLES: Record<Role, string> = {
  TECHNICIEN: 'Technicien',
  RESP_MAINTENANCE: 'Responsable maintenance',
  MAGASINIER: 'Magasinier',
  ADMIN: 'Administrateur',
};
