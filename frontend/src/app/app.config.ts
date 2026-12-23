import { ApplicationConfig, provideBrowserGlobalErrorListeners } from '@angular/core';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { includeBearerTokenInterceptor } from 'keycloak-angular';
import { routes } from './app.routes';
import { provideAuthentification } from './core/auth/auth.providers';
import { erreurInterceptor } from './core/erreurs/erreur.interceptor';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideAuthentification(),
    provideHttpClient(withInterceptors([includeBearerTokenInterceptor, erreurInterceptor])),
    provideRouter(routes, withComponentInputBinding()),
  ],
};
