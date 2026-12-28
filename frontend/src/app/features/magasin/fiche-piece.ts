import { Component, inject, input, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { RouterLink } from '@angular/router';
import { ApiService, lecture, lecturePage } from '../../core/api/api.service';
import { ReferentielService } from '../../core/api/referentiel.service';
import { AuthService } from '../../core/auth/auth.service';
import { Badge } from '../../shared/badge';
import { DialogueService } from '../../shared/dialogue';
import { Etat } from '../../shared/etat';
import { Mouvement, Piece } from '../../shared/modeles';
import { Pagination } from '../../shared/pagination';
import { DateMarocPipe, DirhamsPipe } from '../../shared/pipes';
import { champsPiece } from './formulaire-piece';
import { saisirMouvement } from './saisie-mouvement';

@Component({
  imports: [Badge, DateMarocPipe, DirhamsPipe, Etat, MatButtonModule, Pagination, RouterLink],
  template: `
    <section class="page">
      <app-etat [lecture]="fiche"
        ><ng-template>
          @let p = fiche.value()!;
          <div class="barre">
            <h1>{{ p.reference }} — {{ p.designation }}</h1>
            <app-badge [code]="p.etatDormance" />
            @if (peutGerer) {
              <button mat-stroked-button (click)="modifier(p)">Modifier</button>
              <button mat-stroked-button (click)="modifierSeuils(p)">Seuils</button>
              <button mat-stroked-button (click)="ajouterMouvement(p)">Mouvement</button>
              <button mat-stroked-button (click)="demanderAchat(p)">Demander un achat</button>
            }
          </div>
        </ng-template></app-etat
      >
      @if (fiche.value(); as p) {
        <div class="grille">
          <div class="carte indicateur">
            <span class="legende">Stock physique</span
            ><span class="valeur">{{ p.quantitePhysique }}</span>
          </div>
          <div class="carte indicateur">
            <span class="legende">Disponible</span
            ><span class="valeur">{{ p.quantiteDisponible }}</span>
          </div>
          <div class="carte indicateur">
            <span class="legende">Réservé pour des OT</span
            ><span class="valeur">{{ p.quantiteReservee }}</span>
          </div>
          <div class="carte indicateur">
            <span class="legende">En commande</span
            ><span class="valeur">{{ p.quantiteEnCommande }}</span>
          </div>
        </div>
        @if (p.quantiteManquante > 0) {
          <p class="alerte">
            {{ p.quantiteManquante }} {{ p.unite }}(s) manquent à des OT en attente.
          </p>
        } @else if (p.sousSeuilMin) {
          <p class="alerte">Le stock disponible est au seuil min ou en dessous.</p>
        }
        <div class="carte">
          <h2>Fiche</h2>
          <dl class="definition">
            <dt>Criticité</dt>
            <dd><app-badge [code]="'CRITICITE_' + p.criticite" /></dd>
            <dt>Classe ABC</dt>
            <dd>{{ p.classeAbc }}</dd>
            <dt>Seuils</dt>
            <dd>
              min {{ p.stockMin }}, max {{ p.stockMax
              }}{{
                p.seuilsVerrouilles ? ' (verrouillés : le calcul mensuel ne les change pas)' : ''
              }}
            </dd>
            <dt>Prix unitaire</dt>
            <dd>{{ p.prixUnitaire | dh }}</dd>
            <dt>Valeur du stock</dt>
            <dd>{{ p.valeurStock | dh }}</dd>
            <dt>Fournisseur</dt>
            <dd>
              {{ referentiel.fournisseur(p.fournisseurId) }}, livraison en {{ p.delaiAppro }} jours
            </dd>
            <dt>Emplacement</dt>
            <dd>{{ p.emplacements[0].emplacement }}</dd>
            <dt>Dernière sortie pour un OT</dt>
            <dd>{{ p.dateDerniereSortieOt | dateMaroc: 'jour' }}</dd>
          </dl>
        </div>
      }
      <div class="carte">
        <h2>Mouvements</h2>
        <app-etat
          [lecture]="mouvements"
          [vide]="!mouvements.value()?.content?.length && 'Aucun mouvement.'"
          ><ng-template>
            <div class="defilement">
              <table class="tableau">
                <thead>
                  <tr>
                    <th>Date</th>
                    <th>Type</th>
                    <th class="nombre">Variation</th>
                    <th class="nombre">Stock après</th>
                    <th>OT</th>
                    <th>Motif</th>
                  </tr>
                </thead>
                <tbody>
                  @for (m of mouvements.value()!.content; track m.id) {
                    <tr>
                      <td>{{ m.date | dateMaroc }}</td>
                      <td><app-badge [code]="m.type" /></td>
                      <td class="nombre">{{ m.variation > 0 ? '+' : '' }}{{ m.variation }}</td>
                      <td class="nombre">{{ m.quantitePhysiqueApres }}</td>
                      <td>
                        @if (m.otId) {
                          <a [routerLink]="['/ot', m.otId]">n° {{ m.otId }}</a>
                        }
                      </td>
                      <td>{{ m.motif }}</td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
            <app-pagination
              [page]="mouvements.value()!.page"
              (changer)="page.set($event)"
            /> </ng-template
        ></app-etat>
      </div>
    </section>
  `,
})
export class FichePiece {
  readonly id = input.required<string>();
  private readonly api = inject(ApiService);
  private readonly dialogues = inject(DialogueService);
  protected readonly referentiel = inject(ReferentielService);
  protected readonly peutGerer = inject(AuthService).aUnDesRoles(['MAGASINIER', 'ADMIN']);
  protected readonly page = signal(0);
  protected readonly fiche = lecture<Piece>(() => `pieces/${this.id()}`);
  protected readonly mouvements = lecturePage<Mouvement>(
    () => 'mouvements',
    () => ({
      pieceId: this.id(),
      page: this.page(),
      size: 10,
    }),
  );

  protected async modifier(piece: Piece): Promise<void> {
    const valeurs = await this.dialogues.demander({
      titre: `Modifier ${piece.reference}`,
      champs: champsPiece(this.referentiel.choixFournisseurs()),
      valeurs: { ...piece },
    });
    if (valeurs) {
      await this.agir(
        () => this.api.envoyer('PUT', `pieces/${piece.id}`, valeurs),
        'Pièce modifiée.',
      );
    }
  }

  protected async modifierSeuils(piece: Piece): Promise<void> {
    const valeurs = await this.dialogues.demander({
      titre: `Seuils de ${piece.reference}`,
      champs: [
        {
          cle: 'stockMin',
          libelle: 'Seuil min',
          type: 'nombre',
          min: 0,
          aide: 'Un achat est proposé à partir de ce niveau.',
        },
        {
          cle: 'stockMax',
          libelle: 'Seuil max',
          type: 'nombre',
          min: 0,
          aide: 'Quantité à atteindre après un achat.',
        },
        {
          cle: 'verrouilles',
          libelle: 'Verrouiller : le calcul mensuel ne les changera pas',
          type: 'case',
        },
      ],
      valeurs: {
        stockMin: piece.stockMin,
        stockMax: piece.stockMax,
        verrouilles: piece.seuilsVerrouilles,
      },
    });
    if (valeurs) {
      await this.agir(
        () => this.api.envoyer('PUT', `pieces/${piece.id}/seuils`, valeurs),
        'Seuils enregistrés.',
      );
    }
  }

  protected async ajouterMouvement(piece: Piece): Promise<void> {
    if (await saisirMouvement(this.api, this.dialogues, this.referentiel, piece)) {
      this.recharger();
    }
  }

  protected async demanderAchat(piece: Piece): Promise<void> {
    const valeurs = await this.dialogues.demander({
      titre: `Demander l'achat de ${piece.reference}`,
      action: 'Demander',
      champs: [{ cle: 'quantite', libelle: 'Quantité', type: 'nombre', min: 1 }],
      valeurs: {
        quantite: Math.max(1, piece.stockMax - piece.quantiteDisponible - piece.quantiteEnCommande),
      },
    });
    if (valeurs) {
      await this.agir(
        () =>
          this.api.envoyer('POST', 'demandes-achat', {
            pieceId: piece.id,
            fournisseurId: piece.fournisseurId,
            prixUnitaire: piece.prixUnitaire,
            delaiApproJours: piece.delaiAppro,
            ...valeurs,
          }),
        "Demande d'achat créée.",
      );
    }
  }

  private async agir(action: () => Promise<unknown>, reussite: string): Promise<void> {
    if (await this.api.executer(action, reussite)) {
      this.recharger();
    }
  }

  private recharger(): void {
    this.fiche.reload();
    this.mouvements.reload();
    this.referentiel.rafraichir();
  }
}
