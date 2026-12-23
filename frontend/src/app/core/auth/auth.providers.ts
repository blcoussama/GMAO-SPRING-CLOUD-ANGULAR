import { EnvironmentProviders } from '@angular/core';
import {
  AutoRefreshTokenService,
  INCLUDE_BEARER_TOKEN_INTERCEPTOR_CONFIG,
  IncludeBearerTokenCondition,
  UserActivityService,
  createInterceptorCondition,
  provideKeycloak,
  withAutoRefreshToken,
} from 'keycloak-angular';
import { environment } from '../../../environments/environment';

/** Seules les API de la Gateway reçoivent le jeton (jamais un autre site). */
export const URL_API_GATEWAY = new RegExp(
  `^${environment.apiUrl.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')}/`,
);

/** Conditions d'ajout du jeton par l'intercepteur de keycloak-angular. */
export const CONDITIONS_JETON: IncludeBearerTokenCondition[] = [
  createInterceptorCondition<IncludeBearerTokenCondition>({ urlPattern: URL_API_GATEWAY }),
];

/** Inactivité après laquelle l'utilisateur est déconnecté : celle de la session Keycloak (30 min). */
const INACTIVITE_MAX_MS = 30 * 60 * 1000;

export function provideAuthentification(): EnvironmentProviders {
  return provideKeycloak({
    config: environment.keycloak,
    initOptions: {
      onLoad: 'login-required', // connexion obligatoire avant d'afficher l'application
      pkceMethod: 'S256',
      checkLoginIframe: false, // l'iframe de surveillance est bloquée par les navigateurs récents
    },
    features: [
      withAutoRefreshToken({ onInactivityTimeout: 'logout', sessionTimeout: INACTIVITE_MAX_MS }),
    ],
    providers: [
      AutoRefreshTokenService,
      UserActivityService,
      { provide: INCLUDE_BEARER_TOKEN_INTERCEPTOR_CONFIG, useValue: CONDITIONS_JETON },
    ],
  });
}
