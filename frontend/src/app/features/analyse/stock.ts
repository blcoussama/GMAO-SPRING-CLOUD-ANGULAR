import { Component, computed, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { lecture } from '../../core/api/api.service';
import { Badge } from '../../shared/badge';
import { Etat } from '../../shared/etat';
import { Export } from '../../shared/export';
import { Graphique } from '../../shared/graphique';
import { IndicateursStock } from '../../shared/modeles';
import { DirhamsPipe, TauxPipe } from '../../shared/pipes';
import { moisAvant, moisCourant } from './periodes';

@Component({
  imports: [
    Badge,
    DirhamsPipe,
    Etat,
    Export,
    FormsModule,
    Graphique,
    MatFormFieldModule,
    MatInputModule,
    TauxPipe,
  ],
  template: `
    <section class="page">
      <div class="barre">
        <h1>Analyse du stock</h1>
        <app-export chemin="analytics/stock" [filtres]="filtres()" />
      </div>
      <div class="filtres">
        <mat-form-field>
          <mat-label>De</mat-label>
          <input matInput type="month" [ngModel]="debut()" (ngModelChange)="debut.set($event)" />
        </mat-form-field>
        <mat-form-field>
          <mat-label>À</mat-label>
          <input matInput type="month" [ngModel]="fin()" (ngModelChange)="fin.set($event)" />
        </mat-form-field>
      </div>
      <app-etat [lecture]="indicateurs"
        ><ng-template>
          @let i = indicateurs.value()!;
          @if (!i.donneesAJour) {
            <p class="alerte">Le service du stock ne répond pas : dernières valeurs connues.</p>
          }
          <div class="grille">
            <div class="carte indicateur">
              <span class="legende">Valeur du stock</span
              ><span class="valeur">{{ i.valeurStock | dh }}</span>
            </div>
            <div class="carte indicateur">
              <span class="legende">Valeur immobilisée</span
              ><span class="valeur">{{ i.valeurImmobilisee | dh }}</span>
            </div>
            <div class="carte indicateur">
              <span class="legende">Taux de service réel</span
              ><span class="valeur">{{ i.tauxServiceReel | taux }}</span>
            </div>
            <div class="carte indicateur">
              <span class="legende">Ruptures</span
              ><span class="valeur"
                >{{ i.nbRuptures }}
                <span class="discret">sur {{ i.nbDemandes }} demandes</span></span
              >
            </div>
          </div>
        </ng-template></app-etat
      >
      @if (indicateurs.value(); as i) {
        <div class="carte">
          <h2>Pièces par criticité et classe ABC</h2>
          <div class="defilement">
            <table class="tableau">
              <thead>
                <tr>
                  <th>Criticité</th>
                  @for (c of classes; track c) {
                    <th class="nombre">Classe {{ c }}</th>
                  }
                </tr>
              </thead>
              <tbody>
                @for (n of [1, 2, 3]; track n) {
                  <tr>
                    <td><app-badge [code]="'CRITICITE_' + n" /></td>
                    @for (c of classes; track c) {
                      @let cellule = matrice().get(n + c)!;
                      <td class="nombre">
                        {{ cellule.nbPieces }} pièce{{ cellule.nbPieces > 1 ? 's' : '' }}<br /><span
                          class="discret"
                          >{{ cellule.valeurStock | dh }}</span
                        >
                      </td>
                    }
                  </tr>
                }
              </tbody>
            </table>
          </div>
        </div>
        <div class="deux-colonnes">
          <div class="carte">
            <h2>Valeur du stock en fin de mois (DH)</h2>
            <app-graphique
              [categories]="mois()"
              [series]="valeurs()"
              description="Valeur du stock par mois"
            />
          </div>
          <div class="carte">
            <h2>Ruptures par mois</h2>
            <app-graphique
              [categories]="mois()"
              [series]="ruptures()"
              description="Nombre de ruptures par mois"
            />
          </div>
        </div>
        <div class="carte defilement">
          <table class="tableau">
            <thead>
              <tr>
                <th>Mois</th>
                <th class="nombre">Valeur du stock</th>
                <th class="nombre">Demandes</th>
                <th class="nombre">Ruptures</th>
                <th class="nombre">Taux de service</th>
                <th class="nombre">Pièces consommées</th>
              </tr>
            </thead>
            <tbody>
              @for (m of i.parMois; track m.mois) {
                <tr>
                  <td>{{ m.mois }}</td>
                  <td class="nombre">{{ m.valeurStock | dh }}</td>
                  <td class="nombre">{{ m.nbDemandes }}</td>
                  <td class="nombre">{{ m.nbRuptures }}</td>
                  <td class="nombre">{{ m.tauxServiceReel | taux }}</td>
                  <td class="nombre">{{ m.quantiteConsommee }}</td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      }
    </section>
  `,
})
export class AnalyseStock {
  protected readonly classes = ['A', 'B', 'C'];
  protected readonly debut = signal(moisAvant(moisCourant(), 11));
  protected readonly fin = signal(moisCourant());
  protected readonly filtres = computed(() => ({ debut: this.debut(), fin: this.fin() }));
  protected readonly indicateurs = lecture<IndicateursStock>(
    () => (this.debut() && this.fin() ? 'analytics/stock' : undefined),
    () => this.filtres(),
  );
  protected readonly matrice = computed(
    () => new Map(this.indicateurs.value()?.matrice.map((c) => [c.criticite + c.classeAbc, c])),
  );
  private readonly parMois = computed(() => this.indicateurs.value()?.parMois ?? []);
  protected readonly mois = computed(() => this.parMois().map((m) => m.mois));
  protected readonly valeurs = computed(() => [
    { libelle: 'Valeur du stock', valeurs: this.parMois().map((m) => m.valeurStock) },
  ]);
  protected readonly ruptures = computed(() => [
    { libelle: 'Ruptures', valeurs: this.parMois().map((m) => m.nbRuptures) },
  ]);
}
