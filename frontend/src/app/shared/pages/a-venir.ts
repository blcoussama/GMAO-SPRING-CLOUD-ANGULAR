import { Component, input } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';

/** Écran provisoire d'une route dont l'écran n'est pas encore développé (titre reçu de la route). */
@Component({
  selector: 'app-a-venir',
  imports: [MatIconModule],
  template: `
    <section class="page-vide">
      <mat-icon aria-hidden="true">construction</mat-icon>
      <h1>{{ titre() }}</h1>
      <p>Cet écran est à venir.</p>
    </section>
  `,
  styleUrl: './page-vide.scss',
})
export class AVenir {
  readonly titre = input('');
}
