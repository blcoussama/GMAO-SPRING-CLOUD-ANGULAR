import {
  HttpClient,
  HttpContext,
  HttpErrorResponse,
  HttpParams,
  httpResource,
} from '@angular/common/http';
import { Injectable, computed, inject } from '@angular/core';
import { MatSnackBar } from '@angular/material/snack-bar';
import { firstValueFrom } from 'rxjs';
import { environment } from '../../../environments/environment';
import { Page } from '../../shared/modeles';
import { ERREUR_GEREE_PAR_L_ECRAN } from '../erreurs/erreur.interceptor';

type Valeur = string | number | boolean | null | undefined;
export type Filtres = Record<string, Valeur | readonly (string | number)[]>;

/** Paramètres d'URL ; un filtre vide (null, undefined, '') n'est pas envoyé. */
export function parametres(filtres: Filtres): HttpParams {
  let resultat = new HttpParams();
  for (const [cle, valeur] of Object.entries(filtres)) {
    for (const element of Array.isArray(valeur) ? valeur : [valeur]) {
      if (element !== null && element !== undefined && element !== '') {
        resultat = resultat.append(cle, element);
      }
    }
  }
  return resultat;
}

/**
 * Lecture suivie : relue à chaque changement d'un filtre. Un chemin undefined ne lit rien.
 * value() vaut undefined tant que les données manquent, même après une erreur (Angular lèverait une exception).
 */
export function lecture<T>(chemin: () => string | undefined, filtres: () => Filtres = () => ({})) {
  const ressource = httpResource<T>(() => {
    const adresse = chemin();
    return adresse === undefined
      ? undefined
      : { url: `${environment.apiUrl}/${adresse}`, params: parametres(filtres()) };
  });
  return {
    value: computed(() => (ressource.hasValue() ? ressource.value() : undefined)),
    isLoading: ressource.isLoading,
    error: ressource.error,
    hasValue: () => ressource.hasValue(),
    reload: () => ressource.reload(),
  };
}

/** Lecture suivie d'une liste paginée. */
export const lecturePage = <T>(chemin: () => string | undefined, filtres?: () => Filtres) =>
  lecture<Page<T>>(chemin, filtres);

/** Appels à la Gateway. Les messages d'erreur sont affichés par l'intercepteur. */
@Injectable({ providedIn: 'root' })
export class ApiService {
  private readonly http = inject(HttpClient);
  private readonly messages = inject(MatSnackBar);

  lire<T>(chemin: string, filtres: Filtres = {}): Promise<T> {
    return firstValueFrom(
      this.http.get<T>(`${environment.apiUrl}/${chemin}`, { params: parametres(filtres) }),
    );
  }

  /** Le lien ne peut pas porter le jeton : le fichier est lu ici, puis remis au navigateur. */
  async telecharger(chemin: string, filtres: Filtres, nom: string): Promise<void> {
    const fichier = await firstValueFrom(
      this.http.get(`${environment.apiUrl}/${chemin}`, {
        params: parametres(filtres),
        responseType: 'blob',
      }),
    );
    const adresse = URL.createObjectURL(fichier);
    const lien = document.createElement('a');
    lien.href = adresse;
    lien.download = nom;
    lien.click();
    URL.revokeObjectURL(adresse);
  }

  /** erreurGeree : l'écran traite lui-même le refus, aucun message n'est affiché. */
  envoyer<T>(
    methode: 'POST' | 'PUT' | 'PATCH' | 'DELETE',
    chemin: string,
    corps?: unknown,
    erreurGeree = false,
  ): Promise<T> {
    return firstValueFrom(
      this.http.request<T>(methode, `${environment.apiUrl}/${chemin}`, {
        body: corps,
        context: new HttpContext().set(ERREUR_GEREE_PAR_L_ECRAN, erreurGeree),
      }),
    );
  }

  /** Lance une action et annonce sa réussite ; renvoie faux si le serveur l'a refusée. */
  async executer(action: () => Promise<unknown>, reussite: string): Promise<boolean> {
    try {
      await action();
    } catch (erreur) {
      if (erreur instanceof HttpErrorResponse) {
        return false;
      }
      throw erreur;
    }
    this.annoncer(reussite);
    return true;
  }

  annoncer(message: string): void {
    this.messages.open(message, undefined, { duration: 3000 });
  }
}
