import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import {
  INCLUDE_BEARER_TOKEN_INTERCEPTOR_CONFIG,
  includeBearerTokenInterceptor,
} from 'keycloak-angular';
import Keycloak from 'keycloak-js';
import { environment } from '../../../environments/environment';
import { CONDITIONS_JETON } from './auth.providers';

describe('Jeton Bearer (intercepteur de keycloak-angular avec la configuration de l’application)', () => {
  let http: HttpClient;
  let backend: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([includeBearerTokenInterceptor])),
        provideHttpClientTesting(),
        {
          provide: Keycloak,
          useValue: {
            authenticated: true,
            token: 'jeton-test',
            updateToken: vi.fn().mockResolvedValue(false),
          },
        },
        { provide: INCLUDE_BEARER_TOKEN_INTERCEPTOR_CONFIG, useValue: CONDITIONS_JETON },
      ],
    });
    http = TestBed.inject(HttpClient);
    backend = TestBed.inject(HttpTestingController);
  });

  afterEach(() => backend.verify());

  it('jeton_quandAppelGateway_ajouteEnTeteBearer', async () => {
    const url = `${environment.apiUrl}/stock/pieces`;
    http.get(url).subscribe();
    const requete = await vi.waitFor(() => backend.expectOne(url));
    expect(requete.request.headers.get('Authorization')).toBe('Bearer jeton-test');
    requete.flush([]);
  });

  it('jeton_quandAppelKeycloak_aucunEnTete', () => {
    const url = `${environment.keycloak.url}/realms/gmao/account`;
    http.get(url).subscribe();
    const requete = backend.expectOne(url);
    expect(requete.request.headers.has('Authorization')).toBe(false);
    requete.flush({});
  });

  it('jeton_quandAppelAutreSite_aucunEnTete', () => {
    const url = 'https://fonts.googleapis.com/css2';
    http.get(url).subscribe();
    const requete = backend.expectOne(url);
    expect(requete.request.headers.has('Authorization')).toBe(false);
    requete.flush('');
  });

  it('jeton_quandAdresseCommenceCommeGatewaySansApi_aucunEnTete', () => {
    const url = 'http://localhost:8080/apix';
    http.get(url).subscribe();
    const requete = backend.expectOne(url);
    expect(requete.request.headers.has('Authorization')).toBe(false);
    requete.flush({});
  });
});
