import { NgTemplateOutlet } from '@angular/common';
import { Component, Signal, TemplateRef, computed, contentChild, input } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatProgressBarModule } from '@angular/material/progress-bar';

/** Lecture affichée par un écran : forme commune des ressources Angular. */
interface Lecture {
  isLoading: Signal<boolean>;
  error: Signal<unknown>;
  hasValue(): boolean;
  reload(): boolean;
}

/**
 * Entoure une liste ou une fiche : chargement, service indisponible, ou liste vide.
 * Le contenu est donné dans un <ng-template> : il n'est créé qu'une fois les données arrivées.
 */
@Component({
  selector: 'app-etat',
  imports: [NgTemplateOutlet, MatButtonModule, MatProgressBarModule],
  template: `
    @if (lecture().isLoading()) {
      <mat-progress-bar mode="indeterminate" aria-label="Chargement" />
    }
    @if (lecture().error()) {
      <div class="message">
        <p>Ces données sont momentanément indisponibles.</p>
        <button mat-stroked-button (click)="lecture().reload()">Réessayer</button>
      </div>
    } @else if (pret() && vide()) {
      <p class="message">{{ vide() }}</p>
    } @else if (pret()) {
      <ng-container [ngTemplateOutlet]="contenu()" />
    }
  `,
})
export class Etat {
  readonly lecture = input.required<Lecture>();
  /** Message à afficher à la place du contenu ; vide ou absent : le contenu est affiché. */
  readonly vide = input<string | false>(false);
  protected readonly contenu = contentChild.required(TemplateRef);
  protected readonly pret = computed(() => !this.lecture().error() && this.lecture().hasValue());
}
