import { HttpErrorResponse } from '@angular/common/http';
import { MESSAGES, messageErreur } from './message-erreur';

const erreur = (status: number, error: unknown = null) => new HttpErrorResponse({ status, error });

const corpsApi = (status: number, code: string, message: string) => ({
  status,
  code,
  message,
  timestamp: '2026-12-23T10:00:00Z',
});

describe('messageErreur', () => {
  it.each([0, 502, 503, 504])('messageErreur_quandStatut%i_serviceIndisponible', (status) => {
    expect(messageErreur(erreur(status))).toBe(MESSAGES.indisponible);
  });

  it('messageErreur_quandIndisponibleAvecMessageApi_resteServiceIndisponible', () => {
    expect(messageErreur(erreur(503, corpsApi(503, 'X', 'Détail technique')))).toBe(
      MESSAGES.indisponible,
    );
  });

  it('messageErreur_quand401_sessionExpiree', () => {
    expect(messageErreur(erreur(401))).toBe(MESSAGES.sessionExpiree);
  });

  it('messageErreur_quand403AvecMessageApi_afficheMessageDuService', () => {
    const message = "Cet OT n'est pas affecté à vous.";
    expect(messageErreur(erreur(403, corpsApi(403, 'OT_NON_AFFECTE', message)))).toBe(message);
  });

  it('messageErreur_quand403SansMessage_accesRefuse', () => {
    expect(messageErreur(erreur(403))).toBe(MESSAGES.accesRefuse);
  });

  it('messageErreur_quandErreurMetier_afficheMessageDuService', () => {
    const message = 'Stock insuffisant pour la pièce demandée.';
    expect(messageErreur(erreur(409, corpsApi(409, 'STOCK_INSUFFISANT', message)))).toBe(message);
  });

  it('messageErreur_quand500SansCorps_erreurInattendue', () => {
    expect(messageErreur(erreur(500))).toBe(MESSAGES.inattendue);
  });

  it('messageErreur_quandCorpsNonJson_erreurInattendue', () => {
    expect(messageErreur(erreur(500, '<html>Erreur</html>'))).toBe(MESSAGES.inattendue);
  });
});
