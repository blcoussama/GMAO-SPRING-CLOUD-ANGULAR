import { Component, DestroyRef, computed, effect, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { ApiService, lecturePage } from '../../core/api/api.service';
import { Badge } from '../../shared/badge';
import { DialogueService } from '../../shared/dialogue';
import { Etat } from '../../shared/etat';
import { Execution } from '../../shared/modeles';
import { Pagination } from '../../shared/pagination';
import { DateMarocPipe, MoisPipe } from '../../shared/pipes';

const NOMS_JOBS: Record<string, string> = {
  classificationAbcJob: 'Classification ABC',
  recalculSeuilsJob: 'Seuils',
  piecesDormantesJob: 'Pièces dormantes',
  envoiResultatsStock: 'Envoi au stock',
};
const RELECTURE_MS = 2000;

@Component({
  imports: [Badge, DateMarocPipe, MoisPipe, Etat, MatButtonModule, Pagination],
  template: `
    <section class="page">
      <div class="barre">
        <h1>Calcul mensuel</h1>
        <button mat-flat-button [disabled]="enCours()" (click)="lancer()">Lancer le calcul</button>
      </div>
      <p class="discret">
        Il recalcule les classes ABC, les seuils et les pièces dormantes d'après les 12 derniers
        mois terminés. Il se lance aussi seul, au moment choisi dans les paramètres.
      </p>
      <app-etat
        [lecture]="liste"
        [vide]="!liste.value()?.content?.length && 'Aucun calcul n\\'a encore été lancé.'"
        ><ng-template>
          @for (e of liste.value()!.content; track e.id) {
            <article class="carte espacee">
              <div class="barre">
                <h2>{{ e.dateDebut | dateMaroc }} — jusqu'à {{ e.periode | mois }}</h2>
                <span class="discret">{{
                  e.declenchement === 'MANUEL' ? 'Lancé à la main' : 'Automatique'
                }}</span>
                <app-badge [code]="e.statut" />
              </div>
              @if (e.messageErreur) {
                <p class="alerte">{{ e.messageErreur }} Les anciens seuils sont conservés.</p>
              }
              @if (e.dureeSecondes !== null) {
                <span class="discret">
                  Durée : {{ e.dureeSecondes }} s
                  @if (e.nouvellesPiecesDormantes !== null) {
                    · {{ e.nouvellesPiecesDormantes }} nouvelle(s) pièce(s) dormante(s)
                  }
                </span>
              }
              @if (e.jobs.length) {
                <div class="defilement">
                  <table class="tableau">
                    <thead>
                      <tr>
                        <th>Étape</th>
                        <th>Résultat</th>
                        <th class="nombre">Pièces lues</th>
                        <th class="nombre">Écrites</th>
                        <th class="nombre">Ignorées</th>
                      </tr>
                    </thead>
                    <tbody>
                      @for (j of e.jobs; track j.nom) {
                        <tr>
                          <td>{{ noms[j.nom] ?? j.nom }}</td>
                          <td><app-badge [code]="j.statut" /></td>
                          <td class="nombre">{{ j.lus }}</td>
                          <td class="nombre">{{ j.ecrits }}</td>
                          <td class="nombre">{{ j.ignores }}</td>
                        </tr>
                      }
                    </tbody>
                  </table>
                </div>
              }
            </article>
          }
          <app-pagination [page]="liste.value()!.page" (changer)="page.set($event)" /> </ng-template
      ></app-etat>
    </section>
  `,
  styles: `
    .espacee {
      margin-bottom: 16px;
    }
  `,
})
export class CalculMensuel {
  private readonly api = inject(ApiService);
  private readonly dialogues = inject(DialogueService);
  protected readonly noms = NOMS_JOBS;
  protected readonly page = signal(0);
  protected readonly liste = lecturePage<Execution>(
    () => 'batch/executions',
    () => ({ page: this.page(), size: 5 }),
  );
  protected readonly enCours = computed(
    () => !!this.liste.value()?.content.some((e) => e.statut === 'EN_COURS'),
  );

  constructor() {
    // Pendant un calcul, la liste est relue jusqu'à la fin
    let attente: ReturnType<typeof setTimeout> | undefined;
    effect(() => {
      clearTimeout(attente);
      if (this.enCours() && !this.liste.isLoading()) {
        attente = setTimeout(() => this.liste.reload(), RELECTURE_MS);
      }
    });
    inject(DestroyRef).onDestroy(() => clearTimeout(attente));
  }

  protected async lancer(): Promise<void> {
    if (
      await this.dialogues.confirmer(
        'Lancer le calcul mensuel',
        "Les seuils non verrouillés seront remplacés, et des demandes d'achat pourront être créées.",
        'Lancer',
      )
    ) {
      await this.api.executer(
        () => this.api.envoyer('POST', 'batch/calcul-mensuel/lancer'),
        'Calcul lancé.',
      );
      this.liste.reload();
    }
  }
}
