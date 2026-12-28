import { Component, inject, input, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { ApiService, Filtres } from '../core/api/api.service';

/** Télécharge les indicateurs affichés, avec les mêmes filtres. */
@Component({
  selector: 'app-export',
  imports: [MatButtonModule],
  template: `
    @for (format of formats; track format) {
      <button mat-stroked-button [disabled]="enCours()" (click)="telecharger(format)">
        Exporter en {{ format }}
      </button>
    }
  `,
  styles: `
    :host {
      display: flex;
      gap: 8px;
    }
  `,
})
export class Export {
  /** Adresse de la lecture à exporter, par exemple analytics/stock. */
  readonly chemin = input.required<string>();
  readonly filtres = input.required<Filtres>();
  private readonly api = inject(ApiService);
  protected readonly formats = ['CSV', 'PDF'] as const;
  protected readonly enCours = signal(false);

  protected async telecharger(format: string): Promise<void> {
    this.enCours.set(true);
    const nom = `${this.chemin().split('/').at(-1)}.${format.toLowerCase()}`;
    await this.api.executer(
      () => this.api.telecharger(`${this.chemin()}/export`, { ...this.filtres(), format }, nom),
      `${nom} téléchargé.`,
    );
    this.enCours.set(false);
  }
}
