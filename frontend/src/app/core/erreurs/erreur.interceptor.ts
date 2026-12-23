import { HttpContextToken, HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { MatSnackBar } from '@angular/material/snack-bar';
import { catchError, throwError } from 'rxjs';
import { AuthService } from '../auth/auth.service';
import { messageErreur } from './message-erreur';

/**
 * À mettre à `true` dans le contexte d'une requête dont l'écran affiche
 * lui-même l'erreur (par exemple une boîte de dialogue pour OT_DEJA_EN_COURS).
 */
export const ERREUR_GEREE_PAR_L_ECRAN = new HttpContextToken<boolean>(() => false);

const DUREE_AFFICHAGE_MS = 6000;

/** Affiche un message clair en français pour toute erreur HTTP, puis la transmet à l'appelant. */
export const erreurInterceptor: HttpInterceptorFn = (req, next) => {
  const snackBar = inject(MatSnackBar);
  const auth = inject(AuthService);

  return next(req).pipe(
    catchError((erreur: unknown) => {
      if (erreur instanceof HttpErrorResponse && !req.context.get(ERREUR_GEREE_PAR_L_ECRAN)) {
        if (erreur.status === 401) {
          snackBar
            .open(messageErreur(erreur), 'Se reconnecter')
            .onAction()
            .subscribe(() => void auth.reconnecter());
        } else {
          snackBar.open(messageErreur(erreur), 'Fermer', { duration: DUREE_AFFICHAGE_MS });
        }
      }
      return throwError(() => erreur);
    }),
  );
};
