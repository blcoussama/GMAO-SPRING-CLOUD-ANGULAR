import { Component, computed, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { RouterLink } from '@angular/router';
import { ApiService, lecturePage } from '../../core/api/api.service';
import { AuthService } from '../../core/auth/auth.service';
import { DialogueService } from '../../shared/dialogue';
import { Etat } from '../../shared/etat';
import { Piece } from '../../shared/modeles';
import { DateMarocPipe, DirhamsPipe } from '../../shared/pipes';

const DECISIONS = [
  { valeur: 'CONSERVER', libelle: 'Conserver : elle resservira' },
  { valeur: 'NE_PLUS_RACHETER', libelle: 'Ne plus en racheter' },
  { valeur: 'RETOUR_FOURNISSEUR', libelle: 'Retourner au fournisseur' },
  { valeur: 'MISE_AU_REBUT', libelle: 'Mettre au rebut' },
];

@Component({
  imports: [DateMarocPipe, DirhamsPipe, Etat, MatButtonModule, RouterLink],
  template: `
    <section class="page">
      <h1>Pièces dormantes</h1>
      <p class="discret">
        En stock depuis au moins 12 mois et jamais sorties pour un OT depuis 12 mois. Le calcul
        mensuel met cette liste à jour.
      </p>
      <app-etat
        [lecture]="liste"
        [vide]="!liste.value()?.content?.length && 'Aucune pièce dormante.'"
        ><ng-template>
          <div class="carte indicateur">
            <span class="legende">Valeur immobilisée</span
            ><span class="valeur">{{ total() | dh }}</span>
          </div>
          <div class="carte defilement suite">
            <table class="tableau">
              <thead>
                <tr>
                  <th>Pièce</th>
                  <th class="nombre">Quantité</th>
                  <th class="nombre">Prix unitaire</th>
                  <th class="nombre">Valeur immobilisée</th>
                  <th>Dernière sortie</th>
                  <th></th>
                </tr>
              </thead>
              <tbody>
                @for (p of pieces(); track p.id) {
                  <tr>
                    <td>
                      <a [routerLink]="['/magasin/pieces', p.id]"
                        >{{ p.reference }} — {{ p.designation }}</a
                      >
                    </td>
                    <td class="nombre">{{ p.quantitePhysique }}</td>
                    <td class="nombre">{{ p.prixUnitaire | dh }}</td>
                    <td class="nombre">{{ p.valeurStock | dh }}</td>
                    <td>
                      {{
                        p.dateDerniereSortieOt
                          ? (p.dateDerniereSortieOt | dateMaroc: 'jour')
                          : 'Jamais'
                      }}
                    </td>
                    <td class="actions">
                      @if (peutDecider) {
                        <button mat-flat-button (click)="decider(p)">Décider</button>
                      }
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        </ng-template></app-etat
      >
    </section>
  `,
  styles: `
    .suite {
      margin-top: 16px;
    }
  `,
})
export class PiecesDormantes {
  private readonly api = inject(ApiService);
  private readonly dialogues = inject(DialogueService);
  protected readonly peutDecider = inject(AuthService).aUnDesRoles(['MAGASINIER', 'ADMIN']);
  protected readonly liste = lecturePage<Piece>(
    () => 'pieces',
    () => ({ etatDormance: 'DORMANTE', size: 1000 }),
  );
  /** Les plus chères d'abord : ce sont elles qui immobilisent le plus d'argent. */
  protected readonly pieces = computed(() =>
    [...(this.liste.value()?.content ?? [])].sort((a, b) => b.valeurStock - a.valeurStock),
  );
  protected readonly total = computed(() =>
    this.pieces().reduce((somme, p) => somme + p.valeurStock, 0),
  );

  protected async decider(piece: Piece): Promise<void> {
    const valeurs = await this.dialogues.demander({
      titre: `Que faire de ${piece.reference} ?`,
      valeurs: { quantite: piece.quantiteDisponible },
      champs: [
        { cle: 'decision', libelle: 'Décision', type: 'choix', choix: DECISIONS },
        {
          cle: 'quantite',
          libelle: 'Quantité',
          type: 'nombre',
          min: 1,
          max: piece.quantiteDisponible,
          facultatif: true,
          aide: 'Pour un retour au fournisseur ou une mise au rebut.',
        },
        { cle: 'motif', libelle: 'Motif', type: 'zone' },
      ],
    });
    if (!valeurs) {
      return;
    }
    const sortie = ['RETOUR_FOURNISSEUR', 'MISE_AU_REBUT'].includes(valeurs['decision']);
    if (
      await this.api.executer(
        () =>
          this.api.envoyer('POST', `pieces/${piece.id}/decision-dormance`, {
            ...valeurs,
            quantite: sortie ? valeurs['quantite'] : null,
          }),
        'Décision enregistrée.',
      )
    ) {
      this.liste.reload();
    }
  }
}
