import { Component, computed, inject, linkedSignal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { ApiService, lecture } from '../../core/api/api.service';
import { Etat } from '../../shared/etat';
import { Parametre } from '../../shared/modeles';

@Component({
  imports: [Etat, FormsModule, MatButtonModule, MatFormFieldModule, MatInputModule],
  template: `
    <section class="page">
      <div class="barre">
        <h1>Paramètres</h1>
        <button mat-flat-button [disabled]="modifies().length === 0" (click)="enregistrer()">
          Enregistrer ({{ modifies().length }})
        </button>
      </div>
      <p class="discret">Pris en compte au calcul mensuel suivant.</p>
      <app-etat [lecture]="liste"
        ><ng-template>
          <div class="carte defilement">
            <table class="tableau">
              <thead>
                <tr>
                  <th>Paramètre</th>
                  <th>Valeur</th>
                </tr>
              </thead>
              <tbody>
                @for (p of liste.value()!; track p.cle) {
                  <tr>
                    <td>
                      {{ p.description }}
                      <div class="discret">{{ p.cle }}</div>
                    </td>
                    <td>
                      <mat-form-field subscriptSizing="dynamic">
                        <input
                          matInput
                          [attr.aria-label]="p.description"
                          [ngModel]="valeurs()[p.cle]"
                          (ngModelChange)="changer(p.cle, $event)"
                        />
                      </mat-form-field>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div> </ng-template
      ></app-etat>
    </section>
  `,
})
export class Parametres {
  private readonly api = inject(ApiService);
  protected readonly liste = lecture<Parametre[]>(() => 'batch/parametres');
  protected readonly valeurs = linkedSignal<Record<string, string>>(() =>
    Object.fromEntries((this.liste.value() ?? []).map((p) => [p.cle, p.valeur])),
  );
  protected readonly modifies = computed(() =>
    (this.liste.value() ?? [])
      .filter((p) => this.valeurs()[p.cle] !== p.valeur)
      .map((p) => ({ cle: p.cle, valeur: this.valeurs()[p.cle] })),
  );

  protected changer(cle: string, valeur: string): void {
    this.valeurs.update((actuelles) => ({ ...actuelles, [cle]: valeur }));
  }

  protected async enregistrer(): Promise<void> {
    if (
      await this.api.executer(
        () => this.api.envoyer('PUT', 'batch/parametres', this.modifies()),
        'Paramètres enregistrés.',
      )
    ) {
      this.liste.reload();
    }
  }
}
