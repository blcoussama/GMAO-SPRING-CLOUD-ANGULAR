import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { Router, RouterLink } from '@angular/router';
import { ApiService, lecturePage } from '../../core/api/api.service';
import { ReferentielService } from '../../core/api/referentiel.service';
import { AuthService } from '../../core/auth/auth.service';
import { Badge } from '../../shared/badge';
import { DialogueService } from '../../shared/dialogue';
import { Etat } from '../../shared/etat';
import { CRITICITES, options } from '../../shared/libelles';
import { Piece } from '../../shared/modeles';
import { Pagination } from '../../shared/pagination';
import { champsPiece } from './formulaire-piece';

@Component({
  imports: [
    Badge,
    Etat,
    FormsModule,
    MatButtonModule,
    MatCheckboxModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    Pagination,
    RouterLink,
  ],
  template: `
    <section class="page">
      <div class="barre">
        <h1>Stock et catalogue</h1>
        @if (peutGerer) {
          <button mat-flat-button (click)="creer()">Nouvelle pièce</button>
        }
      </div>
      <div class="filtres">
        <mat-form-field>
          <mat-label>Référence ou désignation</mat-label>
          <input
            matInput
            [ngModel]="recherche()"
            (ngModelChange)="recherche.set($event); page.set(0)"
          />
        </mat-form-field>
        <mat-form-field>
          <mat-label>Classe ABC</mat-label>
          <mat-select [ngModel]="classe()" (ngModelChange)="classe.set($event); page.set(0)">
            <mat-option [value]="null">Toutes</mat-option>
            @for (c of ['A', 'B', 'C']; track c) {
              <mat-option [value]="c">Classe {{ c }}</mat-option>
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
        <mat-form-field>
          <mat-label>Utilisation</mat-label>
          <mat-select [ngModel]="dormance()" (ngModelChange)="dormance.set($event); page.set(0)">
            <mat-option [value]="null">Toutes</mat-option>
            @for (o of dormances; track o.valeur) {
              <mat-option [value]="o.valeur">{{ o.libelle }}</mat-option>
            }
          </mat-select>
        </mat-form-field>
        <mat-checkbox [ngModel]="sousSeuil()" (ngModelChange)="sousSeuil.set($event); page.set(0)"
          >Sous le seuil min</mat-checkbox
        >
      </div>
      <app-etat
        [lecture]="liste"
        [vide]="!liste.value()?.content?.length && 'Aucune pièce ne correspond.'"
        ><ng-template>
          <div class="carte defilement">
            <table class="tableau">
              <thead>
                <tr>
                  <th>Référence</th>
                  <th>Désignation</th>
                  <th>Classe</th>
                  <th>Criticité</th>
                  <th class="nombre">Physique</th>
                  <th class="nombre">Disponible</th>
                  <th class="nombre">En commande</th>
                  <th class="nombre">Seuils</th>
                  <th>Alerte</th>
                </tr>
              </thead>
              <tbody>
                @for (p of liste.value()!.content; track p.id) {
                  <tr>
                    <td>
                      <a [routerLink]="['/magasin/pieces', p.id]">{{ p.reference }}</a>
                    </td>
                    <td>{{ p.designation }}</td>
                    <td>{{ p.classeAbc }}</td>
                    <td><app-badge [code]="'CRITICITE_' + p.criticite" /></td>
                    <td class="nombre">{{ p.quantitePhysique }}</td>
                    <td class="nombre">{{ p.quantiteDisponible }}</td>
                    <td class="nombre">{{ p.quantiteEnCommande }}</td>
                    <td class="nombre">{{ p.stockMin }} – {{ p.stockMax }}</td>
                    <td>
                      @if (p.sousSeuilMin) {
                        <span class="badge attention">Sous le seuil</span>
                      }
                    </td>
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
export class StockCatalogue {
  private readonly api = inject(ApiService);
  private readonly dialogues = inject(DialogueService);
  private readonly referentiel = inject(ReferentielService);
  private readonly router = inject(Router);
  protected readonly peutGerer = inject(AuthService).aUnDesRoles(['MAGASINIER', 'ADMIN']);
  protected readonly criticites = CRITICITES;
  protected readonly dormances = options('ACTIVE', 'ROTATION_LENTE', 'DORMANTE', 'STRATEGIQUE');
  protected readonly recherche = signal('');
  protected readonly classe = signal<string | null>(null);
  protected readonly criticite = signal<number | null>(null);
  protected readonly dormance = signal<string | null>(null);
  protected readonly sousSeuil = signal(false);
  protected readonly page = signal(0);
  protected readonly liste = lecturePage<Piece>(
    () => 'pieces',
    () => ({
      recherche: this.recherche(),
      classeAbc: this.classe(),
      criticite: this.criticite(),
      etatDormance: this.dormance(),
      sousSeuilMin: this.sousSeuil(),
      page: this.page(),
    }),
  );

  protected async creer(): Promise<void> {
    const valeurs = await this.dialogues.demander({
      titre: 'Nouvelle pièce',
      action: 'Créer',
      valeurs: { unite: 'pièce', stockMin: 0, stockMax: 0 },
      champs: [
        ...champsPiece(this.referentiel.choixFournisseurs()),
        { cle: 'stockMin', libelle: 'Seuil min', type: 'nombre', min: 0 },
        { cle: 'stockMax', libelle: 'Seuil max', type: 'nombre', min: 0 },
        { cle: 'emplacement', libelle: 'Emplacement au magasin' },
      ],
    });
    let creee: Piece | undefined;
    if (
      valeurs &&
      (await this.api.executer(async () => {
        creee = await this.api.envoyer<Piece>('POST', 'pieces', valeurs);
      }, "Pièce créée. Saisissez son stock par une correction d'inventaire."))
    ) {
      this.referentiel.rafraichir();
      void this.router.navigate(['/magasin/pieces', creee!.id]);
    }
  }
}
