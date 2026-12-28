import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { Router, RouterLink } from '@angular/router';
import { ApiService, lecture, lecturePage } from '../../core/api/api.service';
import { ReferentielService } from '../../core/api/referentiel.service';
import { AuthService } from '../../core/auth/auth.service';
import { Badge } from '../../shared/badge';
import { DialogueService } from '../../shared/dialogue';
import { Etat } from '../../shared/etat';
import { CRITICITES, options } from '../../shared/libelles';
import { Atelier, Equipement } from '../../shared/modeles';
import { Pagination } from '../../shared/pagination';
import { champsEquipement } from './formulaire';

@Component({
  imports: [
    Badge,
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
        <h1>Équipements</h1>
        @if (peutGerer) {
          <button mat-flat-button (click)="creer()">Nouvel équipement</button>
        }
      </div>
      <div class="filtres">
        <mat-form-field>
          <mat-label>Code ou désignation</mat-label>
          <input
            matInput
            [ngModel]="recherche()"
            (ngModelChange)="recherche.set($event); page.set(0)"
          />
        </mat-form-field>
        <mat-form-field>
          <mat-label>Atelier</mat-label>
          <mat-select [ngModel]="atelier()" (ngModelChange)="atelier.set($event); page.set(0)">
            <mat-option [value]="null">Tous</mat-option>
            @for (a of ateliers.value(); track a.id) {
              <mat-option [value]="a.id">{{ a.site }} – {{ a.nom }}</mat-option>
            }
          </mat-select>
        </mat-form-field>
        <mat-form-field>
          <mat-label>État</mat-label>
          <mat-select [ngModel]="statut()" (ngModelChange)="statut.set($event); page.set(0)">
            <mat-option [value]="null">Tous</mat-option>
            @for (o of statuts; track o.valeur) {
              <mat-option [value]="o.valeur">{{ o.libelle }}</mat-option>
            }
          </mat-select>
        </mat-form-field>
        <mat-form-field>
          <mat-label>Criticité</mat-label>
          <mat-select [ngModel]="criticite()" (ngModelChange)="criticite.set($event); page.set(0)">
            <mat-option [value]="null">Toutes</mat-option>
            @for (o of criticites; track o.valeur) {
              <mat-option [value]="o.valeur">{{ o.libelle }}</mat-option>
            }
          </mat-select>
        </mat-form-field>
      </div>
      <app-etat
        [lecture]="liste"
        [vide]="!liste.value()?.content?.length && 'Aucun équipement ne correspond.'"
        ><ng-template>
          <div class="carte defilement">
            <table class="tableau">
              <thead>
                <tr>
                  <th>Code</th>
                  <th>Désignation</th>
                  <th>Site</th>
                  <th>Atelier</th>
                  <th>Criticité</th>
                  <th>État</th>
                </tr>
              </thead>
              <tbody>
                @for (e of liste.value()!.content; track e.id) {
                  <tr>
                    <td>
                      <a [routerLink]="['/equipements', e.id]">{{ e.code }}</a>
                    </td>
                    <td>{{ e.designation }}</td>
                    <td>{{ e.site }}</td>
                    <td>{{ e.atelierNom }}</td>
                    <td><app-badge [code]="'CRITICITE_' + e.criticite" /></td>
                    <td><app-badge [code]="e.statut" /></td>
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
export class ListeEquipements {
  private readonly api = inject(ApiService);
  private readonly dialogues = inject(DialogueService);
  private readonly referentiel = inject(ReferentielService);
  private readonly router = inject(Router);
  protected readonly peutGerer = inject(AuthService).aUnDesRoles(['RESP_MAINTENANCE', 'ADMIN']);
  protected readonly statuts = options('EN_SERVICE', 'EN_PANNE', 'ARCHIVE');
  protected readonly criticites = CRITICITES;
  protected readonly recherche = signal('');
  protected readonly atelier = signal<number | null>(null);
  protected readonly statut = signal<string | null>(null);
  protected readonly criticite = signal<number | null>(null);
  protected readonly page = signal(0);
  protected readonly ateliers = lecture<Atelier[]>(() => 'ateliers');
  protected readonly liste = lecturePage<Equipement>(
    () => 'equipements',
    () => ({
      recherche: this.recherche(),
      atelierId: this.atelier(),
      statut: this.statut(),
      criticite: this.criticite(),
      page: this.page(),
    }),
  );

  protected async creer(): Promise<void> {
    const valeurs = await this.dialogues.demander({
      titre: 'Nouvel équipement',
      champs: champsEquipement(this.ateliers.value() ?? []),
      valeurs: { criticite: 2 },
      action: 'Créer',
    });
    if (!valeurs) {
      return;
    }
    let cree: Equipement | undefined;
    if (
      await this.api.executer(async () => {
        cree = await this.api.envoyer<Equipement>('POST', 'equipements', valeurs);
      }, 'Équipement créé.')
    ) {
      this.referentiel.rafraichir();
      void this.router.navigate(['/equipements', cree!.id]);
    }
  }
}
