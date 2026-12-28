import { Component, computed, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { lecture } from '../../core/api/api.service';
import { Etat } from '../../shared/etat';
import { Export } from '../../shared/export';
import { Graphique } from '../../shared/graphique';
import { Atelier, TempsArret } from '../../shared/modeles';
import { DureePipe, TauxPipe, formaterDuree } from '../../shared/pipes';
import { aujourdHui, moisAvant, moisCourant } from './periodes';

const REGROUPEMENTS = [
  { valeur: 'EQUIPEMENT', libelle: 'Équipement' },
  { valeur: 'ATELIER', libelle: 'Atelier' },
  { valeur: 'MOIS', libelle: 'Mois' },
  { valeur: 'TRIMESTRE', libelle: 'Trimestre' },
  { valeur: 'ANNEE', libelle: 'Année' },
];
/** Groupes affichés dans le graphique ; le tableau les montre tous. */
const MAX_BARRES = 12;

@Component({
  imports: [
    DureePipe,
    Etat,
    Export,
    FormsModule,
    Graphique,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    TauxPipe,
  ],
  template: `
    <section class="page">
      <div class="barre">
        <h1>Temps d'arrêt</h1>
        <app-export chemin="analytics/temps-arret" [filtres]="filtres()" />
      </div>
      <div class="filtres">
        <mat-form-field>
          <mat-label>Du</mat-label>
          <input matInput type="date" [ngModel]="debut()" (ngModelChange)="debut.set($event)" />
        </mat-form-field>
        <mat-form-field>
          <mat-label>Au</mat-label>
          <input matInput type="date" [ngModel]="fin()" (ngModelChange)="fin.set($event)" />
        </mat-form-field>
        <mat-form-field>
          <mat-label>Atelier</mat-label>
          <mat-select [ngModel]="atelier()" (ngModelChange)="atelier.set($event)">
            <mat-option [value]="null">Tous</mat-option>
            @for (a of ateliers.value(); track a.id) {
              <mat-option [value]="a.id">{{ a.nom }}</mat-option>
            }
          </mat-select>
        </mat-form-field>
        <mat-form-field>
          <mat-label>Regrouper par</mat-label>
          <mat-select [ngModel]="regroupement()" (ngModelChange)="regroupement.set($event)">
            @for (r of regroupements; track r.valeur) {
              <mat-option [value]="r.valeur">{{ r.libelle }}</mat-option>
            }
          </mat-select>
        </mat-form-field>
      </div>
      <app-etat [lecture]="mesures"
        ><ng-template>
          @let m = mesures.value()!;
          <div class="grille">
            <div class="carte indicateur">
              <span class="legende">Temps d'arrêt total</span
              ><span class="valeur">{{ m.global.totalMinutes | duree }}</span>
            </div>
            <div class="carte indicateur">
              <span class="legende">Part d'attente de pièce</span
              ><span class="valeur">{{ m.global.partAttentePiece | taux }}</span>
            </div>
            <div class="carte indicateur">
              <span class="legende">Durée moyenne d'un arrêt (MTTR)</span
              ><span class="valeur">{{ m.global.mttrMinutes | duree }}</span>
            </div>
            <div class="carte indicateur">
              <span class="legende">Entre deux pannes (MTBF)</span
              ><span class="valeur">{{ m.global.mtbfMinutes | duree }}</span>
            </div>
          </div>
        </ng-template></app-etat
      >
      @if (mesures.value(); as m) {
        @if (m.groupes.length === 0) {
          <p class="carte message">Aucune panne avec arrêt sur cette période.</p>
        } @else {
          <div class="carte">
            <h2>Où passe le temps d'arrêt</h2>
            @if (m.groupes.length > maxBarres) {
              <span class="discret"
                >Les {{ maxBarres }} plus longs arrêts ; le tableau les donne tous.</span
              >
            }
            <app-graphique
              [horizontal]="true"
              [categories]="categories()"
              [series]="series()"
              [format]="enHeures"
              description="Temps d'arrêt par étape ; les mêmes valeurs sont dans le tableau qui suit"
            />
          </div>
          <div class="carte defilement">
            <table class="tableau">
              <thead>
                <tr>
                  <th>{{ titreGroupe() }}</th>
                  <th class="nombre">Pannes</th>
                  <th class="nombre">Prise en charge</th>
                  <th class="nombre">Diagnostic</th>
                  <th class="nombre">Attente de pièce</th>
                  <th class="nombre">Réparation</th>
                  <th class="nombre">Total</th>
                  <th class="nombre">Part d'attente</th>
                  <th class="nombre">MTTR</th>
                  <th class="nombre">MTBF</th>
                </tr>
              </thead>
              <tbody>
                @for (g of groupes(); track g.cle) {
                  <tr>
                    <td>{{ g.libelle }}</td>
                    <td class="nombre">{{ g.nbPannesAvecArret }}</td>
                    <td class="nombre">{{ g.priseEnChargeMinutes | duree }}</td>
                    <td class="nombre">{{ g.diagnosticMinutes | duree }}</td>
                    <td class="nombre">{{ g.attentePieceMinutes | duree }}</td>
                    <td class="nombre">{{ g.reparationMinutes | duree }}</td>
                    <td class="nombre">{{ g.totalMinutes | duree }}</td>
                    <td class="nombre">{{ g.partAttentePiece | taux }}</td>
                    <td class="nombre">{{ g.mttrMinutes | duree }}</td>
                    <td class="nombre">{{ g.mtbfMinutes | duree }}</td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        }
      }
    </section>
  `,
})
export class TempsArretEcran {
  protected readonly maxBarres = MAX_BARRES;
  protected readonly regroupements = REGROUPEMENTS;
  protected readonly debut = signal(`${moisAvant(moisCourant(), 11)}-01`);
  protected readonly fin = signal(aujourdHui());
  protected readonly atelier = signal<number | null>(null);
  protected readonly regroupement = signal('EQUIPEMENT');
  protected readonly filtres = computed(() => ({
    debut: this.debut(),
    fin: this.fin(),
    atelierId: this.atelier(),
    regroupement: this.regroupement(),
  }));
  protected readonly ateliers = lecture<Atelier[]>(() => 'ateliers');
  protected readonly mesures = lecture<TempsArret>(
    () => (this.debut() && this.fin() ? 'analytics/temps-arret' : undefined),
    () => this.filtres(),
  );
  protected readonly titreGroupe = computed(
    () => REGROUPEMENTS.find((r) => r.valeur === this.regroupement())!.libelle,
  );
  /** Les périodes restent dans l'ordre du temps ; le reste va du plus long arrêt au plus court. */
  protected readonly groupes = computed(() => {
    const groupes = this.mesures.value()?.groupes ?? [];
    return ['EQUIPEMENT', 'ATELIER'].includes(this.regroupement())
      ? [...groupes].sort((a, b) => b.totalMinutes - a.totalMinutes)
      : groupes;
  });
  private readonly affiches = computed(() => this.groupes().slice(0, MAX_BARRES));
  protected readonly categories = computed(() => this.affiches().map((g) => g.libelle));
  protected readonly series = computed(() => [
    { libelle: 'Prise en charge', valeurs: this.affiches().map((g) => g.priseEnChargeMinutes) },
    { libelle: 'Diagnostic', valeurs: this.affiches().map((g) => g.diagnosticMinutes) },
    { libelle: 'Attente de pièce', valeurs: this.affiches().map((g) => g.attentePieceMinutes) },
    { libelle: 'Réparation', valeurs: this.affiches().map((g) => g.reparationMinutes) },
  ]);
  protected readonly enHeures = formaterDuree;
}
