import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { RouterLink } from '@angular/router';
import { lecturePage } from '../../core/api/api.service';
import { ReferentielService } from '../../core/api/referentiel.service';
import { Badge } from '../../shared/badge';
import { Etat } from '../../shared/etat';
import { OtResume } from '../../shared/modeles';
import { Pagination } from '../../shared/pagination';
import { DateMarocPipe } from '../../shared/pipes';

const EN_COURS = ['PLANIFIE', 'EN_DIAGNOSTIC', 'EN_ATTENTE_PIECE', 'EN_REPARATION'];

@Component({
  imports: [
    Badge,
    DateMarocPipe,
    Etat,
    FormsModule,
    MatButtonModule,
    MatButtonToggleModule,
    Pagination,
    RouterLink,
  ],
  template: `
    <section class="page">
      <div class="barre">
        <h1>Mes OT</h1>
        <mat-button-toggle-group
          aria-label="OT affichés"
          [ngModel]="tous()"
          (ngModelChange)="tous.set($event); page.set(0)"
        >
          <mat-button-toggle [value]="false">En cours</mat-button-toggle>
          <mat-button-toggle [value]="true">Tous</mat-button-toggle>
        </mat-button-toggle-group>
      </div>
      <app-etat
        [lecture]="liste"
        [vide]="!liste.value()?.content?.length && 'Aucun OT ne vous est affecté.'"
        ><ng-template>
          <div class="grille larges">
            @for (ot of liste.value()!.content; track ot.id) {
              <article class="carte">
                <div class="barre">
                  <h2>{{ ot.numero }}</h2>
                  <app-badge [code]="'PRIORITE_' + ot.priorite" />
                </div>
                <span>{{ referentiel.equipement(ot.equipementId) }}</span>
                <span>
                  <app-badge [code]="ot.statut" />
                  @if (ot.type === 'PREVENTIF') {
                    <app-badge code="PREVENTIF" />
                  }
                </span>
                <span class="discret">Créé le {{ ot.dateCreation | dateMaroc }}</span>
                <a mat-flat-button [routerLink]="['/ot', ot.id]">Ouvrir</a>
              </article>
            }
          </div>
          <app-pagination [page]="liste.value()!.page" (changer)="page.set($event)" /> </ng-template
      ></app-etat>
    </section>
  `,
  styles: `
    .larges {
      grid-template-columns: repeat(auto-fill, minmax(280px, 1fr));
    }
  `,
})
export class MesOt {
  protected readonly referentiel = inject(ReferentielService);
  protected readonly tous = signal(false);
  protected readonly page = signal(0);
  protected readonly liste = lecturePage<OtResume>(
    () => 'ot',
    () => ({
      statut: this.tous() ? [] : EN_COURS,
      page: this.page(),
    }),
  );
}
