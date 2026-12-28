import { Component, computed, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { Router, RouterLink } from '@angular/router';
import { ApiService, lecturePage } from '../../core/api/api.service';
import { ReferentielService } from '../../core/api/referentiel.service';
import { Badge } from '../../shared/badge';
import { DialogueService } from '../../shared/dialogue';
import { Etat } from '../../shared/etat';
import { libelle } from '../../shared/libelles';
import { OtResume } from '../../shared/modeles';
import { DateMarocPipe } from '../../shared/pipes';
import { demanderPlanification, demanderPreventif } from './planification';

const COLONNES = [
  'CREE',
  'PLANIFIE',
  'EN_DIAGNOSTIC',
  'EN_ATTENTE_PIECE',
  'EN_REPARATION',
  'TERMINE',
];

/** Vue Kanban : une colonne par statut, OT urgents en haut. */
@Component({
  imports: [Badge, DateMarocPipe, Etat, MatButtonModule, RouterLink],
  template: `
    <section class="page large">
      <div class="barre">
        <h1>Tableau des OT</h1>
        <button mat-stroked-button (click)="creerPreventif()">Nouvel OT préventif</button>
        <a mat-flat-button routerLink="/pannes/nouvelle">Signaler une panne</a>
      </div>
      <app-etat [lecture]="liste"
        ><ng-template>
          <div class="kanban">
            @for (colonne of colonnes(); track colonne.statut) {
              <section class="colonne" [attr.aria-label]="colonne.libelle">
                <h2>
                  {{ colonne.libelle }} <span class="discret">({{ colonne.ots.length }})</span>
                </h2>
                @for (ot of colonne.ots; track ot.id) {
                  <article class="carte">
                    <div class="barre">
                      <a class="numero" [routerLink]="['/ot', ot.id]">{{ ot.numero }}</a>
                      <app-badge [code]="'PRIORITE_' + ot.priorite" />
                    </div>
                    @if (ot.type === 'PREVENTIF') {
                      <span><app-badge code="PREVENTIF" /></span>
                    }
                    <span>{{ referentiel.equipement(ot.equipementId) }}</span>
                    <span class="discret">
                      {{ ot.technicienIds.length ? techniciens(ot) : 'Aucun technicien' }} ·
                      {{ ot.dateCreation | dateMaroc }}
                    </span>
                    @if (ot.statut === 'CREE') {
                      <button mat-stroked-button (click)="planifier(ot)">Planifier</button>
                    } @else if (ot.statut === 'TERMINE') {
                      <a mat-stroked-button [routerLink]="['/ot', ot.id]">Lire le compte rendu</a>
                    }
                  </article>
                } @empty {
                  <p class="discret">Aucun OT</p>
                }
              </section>
            }
          </div>
        </ng-template></app-etat
      >
    </section>
  `,
  styles: `
    .large {
      max-width: none;
    }
    .kanban {
      display: grid;
      gap: 12px;
      grid-auto-columns: minmax(230px, 1fr);
      grid-auto-flow: column;
      overflow-x: auto;
    }
    .colonne {
      background: var(--mat-sys-surface-container);
      border-radius: 12px;
      display: flex;
      flex-direction: column;
      gap: 10px;
      padding: 12px;
    }
    .carte {
      padding: 12px 14px;
    }
    .numero {
      flex: 1;
      font-weight: 500;
    }
  `,
})
export class TableauOt {
  private readonly api = inject(ApiService);
  private readonly dialogues = inject(DialogueService);
  private readonly router = inject(Router);
  protected readonly referentiel = inject(ReferentielService);
  protected readonly liste = lecturePage<OtResume>(
    () => 'ot',
    () => ({ statut: COLONNES, size: 500 }),
  );
  protected readonly colonnes = computed(() =>
    COLONNES.map((statut) => ({
      statut,
      libelle: libelle(statut),
      ots: (this.liste.value()?.content ?? []).filter((ot) => ot.statut === statut),
    })),
  );

  protected techniciens(ot: OtResume): string {
    return ot.technicienIds.map((id) => this.referentiel.utilisateur(id)).join(', ');
  }

  protected async creerPreventif(): Promise<void> {
    const ot = await demanderPreventif(this.api, this.dialogues, this.referentiel);
    if (ot) {
      await this.router.navigate(['/ot', ot.id]);
    }
  }

  protected async planifier(ot: OtResume): Promise<void> {
    if (await demanderPlanification(ot, this.api, this.dialogues, this.referentiel)) {
      this.liste.reload();
    }
  }
}
