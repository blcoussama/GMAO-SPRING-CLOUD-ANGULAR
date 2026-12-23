import { TestBed } from '@angular/core/testing';
import Keycloak from 'keycloak-js';
import { AuthService } from './auth.service';

function creerService(tokenParsed?: Record<string, unknown>) {
  const keycloak = {
    tokenParsed,
    logout: vi.fn().mockResolvedValue(undefined),
    login: vi.fn().mockResolvedValue(undefined),
  };
  TestBed.configureTestingModule({ providers: [{ provide: Keycloak, useValue: keycloak }] });
  return { service: TestBed.inject(AuthService), keycloak };
}

describe('AuthService', () => {
  it('roles_quandJetonContientRolesTechniques_garderSeulementRolesApplication', () => {
    const { service } = creerService({
      realm_access: { roles: ['offline_access', 'MAGASINIER', 'default-roles-gmao', 'SERVICE'] },
    });
    expect(service.roles()).toEqual(['MAGASINIER']);
  });

  it('roles_quandAucunJeton_renvoieListeVide', () => {
    const { service } = creerService(undefined);
    expect(service.roles()).toEqual([]);
  });

  it('aUnDesRoles_quandUnRoleCorrespond_renvoieVrai', () => {
    const { service } = creerService({ realm_access: { roles: ['RESP_MAINTENANCE'] } });
    expect(service.aUnDesRoles(['MAGASINIER', 'RESP_MAINTENANCE'])).toBe(true);
    expect(service.aUnDesRoles(['ADMIN'])).toBe(false);
  });

  it('nomAffiche_quandPrenomEtNom_affichePrenomNom', () => {
    const { service } = creerService({
      given_name: 'Salma',
      family_name: 'Idrissi',
      preferred_username: 'technicien',
    });
    expect(service.nomAffiche()).toBe('Salma Idrissi');
  });

  it('nomAffiche_quandNomAbsent_afficheIdentifiant', () => {
    const { service } = creerService({ preferred_username: 'magasinier' });
    expect(service.nomAffiche()).toBe('magasinier');
  });

  it('deconnecter_revientSurRacineDeApplication', async () => {
    const { service, keycloak } = creerService({});
    await service.deconnecter();
    expect(keycloak.logout).toHaveBeenCalledWith({ redirectUri: `${window.location.origin}/` });
  });

  it('reconnecter_renvoieVersConnexionKeycloak', async () => {
    const { service, keycloak } = creerService({});
    await service.reconnecter();
    expect(keycloak.login).toHaveBeenCalled();
  });
});
