import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { ApiService, lecturePage } from '../../core/api/api.service';
import { ReferentielService } from '../../core/api/referentiel.service';
import { Champ, DialogueService } from '../../shared/dialogue';
import { Etat } from '../../shared/etat';
import { Fournisseur } from '../../shared/modeles';
import { Pagination } from '../../shared/pagination';

const CHAMPS: Champ[] = [
  { cle: 'raisonSociale', libelle: 'Raison sociale' },
  { cle: 'email', libelle: 'E-mail', type: 'email' },
  { cle: 'delaiMoyen', libelle: 'Délai moyen de livraison (jours)', type: 'nombre', min: 0 },
];

@Component({
  imports: [Etat, FormsModule, MatButtonModule, MatFormFieldModule, MatInputModule, Pagination],
  template: `
    <section class="page">
      <div class="barre">
        <h1>Fournisseurs</h1>
        <button mat-flat-button (click)="saisir()">Nouveau fournisseur</button>
      </div>
      <div class="filtres">
        <mat-form-field>
          <mat-label>Raison sociale</mat-label>
          <input
            matInput
            [ngModel]="recherche()"
            (ngModelChange)="recherche.set($event); page.set(0)"
          />
        </mat-form-field>
      </div>
      <app-etat
        [lecture]="liste"
        [vide]="!liste.value()?.content?.length && 'Aucun fournisseur ne correspond.'"
        ><ng-template>
          <div class="carte defilement">
            <table class="tableau">
              <thead>
                <tr>
                  <th>Raison sociale</th>
                  <th>E-mail</th>
                  <th class="nombre">Délai moyen</th>
                  <th></th>
                </tr>
              </thead>
              <tbody>
                @for (f of liste.value()!.content; track f.id) {
                  <tr>
                    <td>{{ f.raisonSociale }}</td>
                    <td>{{ f.email }}</td>
                    <td class="nombre">{{ f.delaiMoyen }} jours</td>
                    <td class="actions">
                      <button mat-button (click)="saisir(f)">Modifier</button>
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
export class Fournisseurs {
  private readonly api = inject(ApiService);
  private readonly dialogues = inject(DialogueService);
  private readonly referentiel = inject(ReferentielService);
  protected readonly recherche = signal('');
  protected readonly page = signal(0);
  protected readonly liste = lecturePage<Fournisseur>(
    () => 'fournisseurs',
    () => ({
      recherche: this.recherche(),
      page: this.page(),
    }),
  );

  protected async saisir(fournisseur?: Fournisseur): Promise<void> {
    const valeurs = await this.dialogues.demander({
      titre: fournisseur ? `Modifier ${fournisseur.raisonSociale}` : 'Nouveau fournisseur',
      champs: CHAMPS,
      valeurs: { ...fournisseur },
    });
    if (
      valeurs &&
      (await this.api.executer(
        () =>
          fournisseur
            ? this.api.envoyer('PUT', `fournisseurs/${fournisseur.id}`, valeurs)
            : this.api.envoyer('POST', 'fournisseurs', valeurs),
        'Fournisseur enregistré.',
      ))
    ) {
      this.liste.reload();
      this.referentiel.rafraichir();
    }
  }
}
