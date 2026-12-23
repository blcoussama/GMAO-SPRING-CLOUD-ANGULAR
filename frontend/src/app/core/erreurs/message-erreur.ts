import { HttpErrorResponse } from '@angular/common/http';

/** Corps d'erreur commun des API : { status, code, message, timestamp, details? }. */
interface ErreurApi {
  status: number;
  code: string;
  message: string;
  timestamp: string;
  details?: unknown;
}

export const MESSAGES = {
  indisponible: 'Le service est momentanément indisponible. Réessayez dans quelques instants.',
  sessionExpiree: 'Votre session a expiré. Reconnectez-vous pour continuer.',
  accesRefuse: 'Accès refusé : votre rôle ne permet pas cette action.',
  inattendue: 'Une erreur inattendue est survenue.',
} as const;

/** Statuts d'un service injoignable : réseau coupé (0), ou réponse de la Gateway sans service derrière. */
const STATUTS_INDISPONIBLE = [0, 502, 503, 504];

/** Message en français à afficher pour une erreur HTTP. */
export function messageErreur(erreur: HttpErrorResponse): string {
  if (STATUTS_INDISPONIBLE.includes(erreur.status)) {
    return MESSAGES.indisponible;
  }
  if (erreur.status === 401) {
    return MESSAGES.sessionExpiree;
  }
  const corps = erreur.error as Partial<ErreurApi> | null;
  if (typeof corps?.message === 'string' && corps.message.length > 0) {
    return corps.message;
  }
  return erreur.status === 403 ? MESSAGES.accesRefuse : MESSAGES.inattendue;
}
