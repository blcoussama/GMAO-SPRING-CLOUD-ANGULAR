import { BreakpointObserver } from '@angular/cdk/layout';
import { Component, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { MatBadgeModule } from '@angular/material/badge';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatListModule } from '@angular/material/list';
import { MatSidenavModule } from '@angular/material/sidenav';
import { MatToolbarModule } from '@angular/material/toolbar';
import { MatTooltipModule } from '@angular/material/tooltip';
import { ActivatedRoute, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { map } from 'rxjs';
import { AuthService } from '../core/auth/auth.service';
import { LIBELLES_ROLES } from '../core/auth/roles';
import { NotificationsService } from '../core/notifications/notifications.service';
import { construireMenu } from './menu';

/** Écran principal : en-tête (utilisateur, déconnexion), menu latéral filtré par rôle, contenu. */
@Component({
  selector: 'app-mise-en-page',
  imports: [
    RouterOutlet,
    RouterLink,
    RouterLinkActive,
    MatSidenavModule,
    MatToolbarModule,
    MatListModule,
    MatIconModule,
    MatBadgeModule,
    MatButtonModule,
    MatTooltipModule,
  ],
  templateUrl: './mise-en-page.html',
  styleUrl: './mise-en-page.scss',
})
export class MiseEnPage {
  private readonly auth = inject(AuthService);
  private readonly notifications = inject(NotificationsService);
  protected readonly nonLues = this.notifications.nonLues;
  protected readonly nom = this.auth.nomAffiche();
  protected readonly libelleRoles = this.auth
    .roles()
    .map((role) => LIBELLES_ROLES[role])
    .join(', ');
  protected readonly menu = construireMenu(
    inject(ActivatedRoute).snapshot.routeConfig?.children ?? [],
    this.auth.roles(),
  );
  /** Écran étroit (tablette en portrait) : le menu s'ouvre par-dessus le contenu. */
  protected readonly ecranEtroit = toSignal(
    inject(BreakpointObserver)
      .observe('(max-width: 959.98px)')
      .pipe(map((etat) => etat.matches)),
    { initialValue: false },
  );

  constructor() {
    this.notifications.connecter();
  }

  protected deconnecter(): void {
    void this.auth.deconnecter();
  }
}
