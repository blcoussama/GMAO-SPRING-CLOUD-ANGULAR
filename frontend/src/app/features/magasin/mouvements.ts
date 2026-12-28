import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { RouterLink } from '@angular/router';
import { ApiService, lecturePage } from '../../core/api/api.service';
import { ReferentielService } from '../../core/api/referentiel.service';
import { Badge } from '../../shared/badge';
import { DialogueService } from '../../shared/dialogue';
import { Etat } from '../../shared/etat';
import { options } from '../../shared/libelles';
import { Mouvement } from '../../shared/modeles';
import { Pagination } from '../../shared/pagination';
import { DateMarocPipe } from '../../shared/pipes';
import { saisirMouvement } from './saisie-mouvement';

@Component({
  imports: [
    Badge,
    DateMarocPipe,
    Etat,
    FormsModule,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    Pagination,
    RouterLink,
  ],
  template: `
    <section class="page">
      <div class="barre">
        <h1>Mouvements</h1>
        <button mat-flat-button (click)="ajouter()">Nouveau mouvement</button>
      </div>
      <div class="filtres">
        <mat-form-field>
          <mat-label>Types</mat-label>
          <mat-select multiple [ngModel]="types()" (ngModelChange)="types.set($event); page.set(0)">
            @for (o of choixTypes; track o.valeur) {
              <mat-option [value]="o.valeur">{{ o.libelle }}</mat-option>
            }
          </mat-select>
        </mat-form-field>
        <mat-form-field>
          <mat-label>Du</mat-label>
          <input
            matInput
            type="date"
            [ngModel]="debut()"
            (ngModelChange)="debut.set($event); page.set(0)"
          />
        </mat-form-field>
        <mat-form-field>
          <mat-label>Au</mat-label>
          <input
            matInput
            type="date"
            [ngModel]="fin()"
            (ngModelChange)="fin.set($event); page.set(0)"
          />
        </mat-form-field>
      </div>
      <app-etat
        [lecture]="liste"
        [vide]="!liste.value()?.content?.length && 'Aucun mouvement ne correspond.'"
        ><ng-template>
          <div class="carte defilement">
            <table class="tableau">
              <thead>
                <tr>
                  <th>Date</th>
                  <th>Pièce</th>
                  <th>Type</th>
                  <th class="nombre">Variation</th>
                  <th class="nombre">Stock après</th>
                  <th>Motif</th>
                </tr>
              </thead>
              <tbody>
                @for (m of liste.value()!.content; track m.id) {
                  <tr>
                    <td>{{ m.date | dateMaroc }}</td>
                    <td>
                      <a [routerLink]="['/magasin/pieces', m.pieceId]">{{
                        referentiel.piece(m.pieceId)
                      }}</a>
                    </td>
                    <td><app-badge [code]="m.type" /></td>
                    <td class="nombre">{{ m.variation > 0 ? '+' : '' }}{{ m.variation }}</td>
                    <td class="nombre">{{ m.quantitePhysiqueApres }}</td>
                    <td>{{ m.motif }}</td>
                  </tr>
                }
              </tbody>
            </table>
            <app-pagination [page]="liste.value()!.page" (changer)="page.set($event)" />
          </div> </ng-template
      ></app-etat>
    </section>
  `,
})
export class Mouvements {
  private readonly api = inject(ApiService);
  private readonly dialogues = inject(DialogueService);
  protected readonly referentiel = inject(ReferentielService);
  protected readonly choixTypes = options(
    'ENTREE',
    'SORTIE_OT',
    'RETOUR',
    'CORRECTION_INVENTAIRE',
    'RETOUR_FOURNISSEUR',
    'MISE_AU_REBUT',
  );
  protected readonly types = signal<string[]>([]);
  protected readonly debut = signal('');
  protected readonly fin = signal('');
  protected readonly page = signal(0);
  protected readonly liste = lecturePage<Mouvement>(
    () => 'mouvements',
    () => ({
      type: this.types(),
      debut: this.debut(),
      fin: this.fin(),
      page: this.page(),
    }),
  );

  protected async ajouter(): Promise<void> {
    if (await saisirMouvement(this.api, this.dialogues, this.referentiel)) {
      this.liste.reload();
      this.referentiel.rafraichir();
    }
  }
}
