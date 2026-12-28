import { TestBed } from '@angular/core/testing';
import {
  ActivatedRouteSnapshot,
  Router,
  RouterStateSnapshot,
  UrlTree,
  provideRouter,
} from '@angular/router';
import { AuthService } from './auth.service';
import { roleGuard } from './role.guard';
import { Role } from './roles';

function lancerGarde(rolesRoute: readonly Role[] | undefined, rolesUtilisateur: readonly Role[]) {
  TestBed.configureTestingModule({
    providers: [
      provideRouter([]),
      {
        provide: AuthService,
        useValue: {
          aUnDesRoles: (roles: readonly Role[]) => roles.some((r) => rolesUtilisateur.includes(r)),
        },
      },
    ],
  });
  const route = {
    data: rolesRoute ? { roles: rolesRoute } : {},
  } as unknown as ActivatedRouteSnapshot;
  return TestBed.runInInjectionContext(() => roleGuard(route, {} as RouterStateSnapshot));
}

describe('roleGuard', () => {
  it('roleGuard_quandRouteSansRoles_autorise', () => {
    expect(lancerGarde(undefined, [])).toBe(true);
  });

  it('roleGuard_quandRoleAutorise_autorise', () => {
    expect(lancerGarde(['MAGASINIER', 'ADMIN'], ['ADMIN'])).toBe(true);
  });

  it('roleGuard_quandRoleNonAutorise_redirigeVersAccesRefuse', () => {
    const resultat = lancerGarde(['ADMIN'], ['TECHNICIEN']);
    expect(resultat).toBeInstanceOf(UrlTree);
    expect(TestBed.inject(Router).serializeUrl(resultat as UrlTree)).toBe('/acces-refuse');
  });
});
