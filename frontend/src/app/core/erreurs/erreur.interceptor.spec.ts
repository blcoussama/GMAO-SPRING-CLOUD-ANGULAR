import {
  HttpClient,
  HttpContext,
  HttpErrorResponse,
  provideHttpClient,
  withInterceptors,
} from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { MatSnackBar } from '@angular/material/snack-bar';
import { Subject } from 'rxjs';
import { AuthService } from '../auth/auth.service';
import { ERREUR_GEREE_PAR_L_ECRAN, erreurInterceptor } from './erreur.interceptor';
import { MESSAGES } from './message-erreur';

const URL = 'http://localhost:8080/api/stock/pieces';

describe('erreurInterceptor', () => {
  let http: HttpClient;
  let backend: HttpTestingController;
  let clicAction: Subject<void>;
  let snackBar: { open: ReturnType<typeof vi.fn> };
  let auth: { reconnecter: ReturnType<typeof vi.fn> };

  beforeEach(() => {
    clicAction = new Subject<void>();
    snackBar = { open: vi.fn().mockReturnValue({ onAction: () => clicAction }) };
    auth = { reconnecter: vi.fn().mockResolvedValue(undefined) };
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([erreurInterceptor])),
        provideHttpClientTesting(),
        { provide: MatSnackBar, useValue: snackBar },
        { provide: AuthService, useValue: auth },
      ],
    });
    http = TestBed.inject(HttpClient);
    backend = TestBed.inject(HttpTestingController);
  });

  afterEach(() => backend.verify());

  it('erreur_quandServiceIndisponible_afficheMessageEtTransmetErreur', () => {
    let recue: unknown;
    http.get(URL).subscribe({ error: (e) => (recue = e) });
    backend.expectOne(URL).flush(null, { status: 503, statusText: 'Service Unavailable' });

    expect(snackBar.open).toHaveBeenCalledWith(MESSAGES.indisponible, 'Fermer', { duration: 6000 });
    expect(recue).toBeInstanceOf(HttpErrorResponse);
  });

  it('erreur_quandSessionExpiree_reconnecteSeulementAuClic', () => {
    http.get(URL).subscribe({ error: () => undefined });
    backend.expectOne(URL).flush(null, { status: 401, statusText: 'Unauthorized' });

    expect(snackBar.open).toHaveBeenCalledWith(MESSAGES.sessionExpiree, 'Se reconnecter');
    expect(auth.reconnecter).not.toHaveBeenCalled();
    clicAction.next();
    expect(auth.reconnecter).toHaveBeenCalled();
  });

  it('erreur_quandEcranGereErreur_aucunMessage', () => {
    let recue: unknown;
    const context = new HttpContext().set(ERREUR_GEREE_PAR_L_ECRAN, true);
    http.get(URL, { context }).subscribe({ error: (e) => (recue = e) });
    backend.expectOne(URL).flush(null, { status: 409, statusText: 'Conflict' });

    expect(snackBar.open).not.toHaveBeenCalled();
    expect(recue).toBeInstanceOf(HttpErrorResponse);
  });

  it('erreur_quandReponseReussie_aucunMessage', () => {
    http.get(URL).subscribe();
    backend.expectOne(URL).flush([]);

    expect(snackBar.open).not.toHaveBeenCalled();
  });
});
