import { Component } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { RouterLink } from '@angular/router';

/** Page affichée par le roleGuard quand le rôle connecté n'autorise pas l'écran demandé. */
@Component({
  selector: 'app-acces-refuse',
  imports: [MatButtonModule, MatIconModule, RouterLink],
  template: `
    <section class="page-vide">
      <mat-icon aria-hidden="true">lock</mat-icon>
      <h1>Accès refusé</h1>
      <p>Votre rôle ne permet pas d'ouvrir cet écran.</p>
      <a mat-flat-button routerLink="/tableau-de-bord">Retour au tableau de bord</a>
    </section>
  `,
  styleUrl: './page-vide.scss',
})
export class AccesRefuse {}
