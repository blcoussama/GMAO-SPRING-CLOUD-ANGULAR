import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatSelectModule } from '@angular/material/select';
import { Router, RouterLink } from '@angular/router';
import { ApiService, lecturePage } from '../../core/api/api.service';
import { ReferentielService } from '../../core/api/referentiel.service';
import { AuthService } from '../../core/auth/auth.service';
import { Badge } from '../../shared/badge';
import { DialogueService } from '../../shared/dialogue';
import { Etat } from '../../shared/etat';
import { options } from '../../shared/libelles';
import { DemandeAchat } from '../../shared/modeles';
import { Pagination } from '../../shared/pagination';
import { DateMarocPipe, DirhamsPipe } from '../../shared/pipes';

@Component({
  imports: [
    Badge,
    DateMarocPipe,
    DirhamsPipe,
    Etat,
    FormsModule,
    MatButtonModule,
    MatCheckboxModule,
    MatFormFieldModule,
    MatSelectModule,
    Pagination,
    RouterLink,
  ],
  template: `
    <section class="page">
      <div class="barre">
        <h1>Demandes d'achat</h1>
        @if (peutGerer) {
          <button mat-stroked-button (click)="creer()">Nouvelle demande</button>
          <button mat-flat-button [disabled]="selection().size === 0" (click)="commander()">
            Commander la sélection ({{ selection().size }})
          </button>
        }
      </div>
      <div class="filtres">
        <mat-form-field>
          <mat-label>Statuts</mat-label>
          <mat-select
            multiple
            [ngModel]="statuts()"
            (ngModelChange)="statuts.set($event); page.set(0)"
          >
            @for (o of choixStatuts; track o.valeur) {
              <mat-option [value]="o.valeur">{{ o.libelle }}</mat-option>
            }
          </mat-select>
        </mat-form-field>
      </div>
      <app-etat
        [lecture]="liste"
        [vide]="!liste.value()?.content?.length && 'Aucune demande ne correspond.'"
        ><ng-template>
          <div class="carte defilement">
            <table class="tableau">
              <thead>
                <tr>
                  @if (peutGerer) {
                    <th><span class="discret">Choix</span></th>
                  }
                  <th>N°</th>
                  <th>Pièce</th>
                  <th>Fournisseur</th>
                  <th class="nombre">Quantité</th>
                  <th class="nombre">Montant</th>
                  <th>Créée le</th>
                  <th>Statut</th>
                  <th></th>
                </tr>
              </thead>
              <tbody>
                @for (d of liste.value()!.content; track d.id) {
                  <tr>
                    @if (peutGerer) {
                      <td>
                        @if (d.statut === 'VALIDEE') {
                          <mat-checkbox
                            [aria-label]="'Commander la demande ' + d.id"
                            [checked]="selection().has(d.id)"
                            [disabled]="autreFournisseur(d)"
                            (change)="choisir(d, $event.checked)"
                          />
                        }
                      </td>
                    }
                    <td>{{ d.id }}</td>
                    <td>
                      <a [routerLink]="['/magasin/pieces', d.pieceId]">{{
                        referentiel.piece(d.pieceId)
                      }}</a>
                      @if (d.urgente) {
                        <span class="badge danger">Urgente</span>
                      }
                      @if (d.motifRejet) {
                        <div class="discret">Rejet : {{ d.motifRejet }}</div>
                      }
                    </td>
                    <td>{{ referentiel.fournisseur(d.fournisseurId) }}</td>
                    <td class="nombre">{{ d.quantite }}</td>
                    <td class="nombre">{{ d.quantite * d.prixUnitaire | dh }}</td>
                    <td>{{ d.dateCreation | dateMaroc }}</td>
                    <td><app-badge [code]="d.statut" /></td>
                    <td class="actions">
                      @if (peutGerer && d.statut === 'CREEE') {
                        <button mat-flat-button (click)="valider(d)">Valider</button>
                        <button mat-button (click)="rejeter(d)">Rejeter</button>
                      } @else if (peutGerer && d.statut === 'VALIDEE') {
                        <button mat-button (click)="modifier(d)">Modifier</button>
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
export class DemandesAchat {
  private readonly api = inject(ApiService);
  private readonly dialogues = inject(DialogueService);
  private readonly router = inject(Router);
  protected readonly referentiel = inject(ReferentielService);
  protected readonly peutGerer = inject(AuthService).aUnDesRoles(['MAGASINIER', 'ADMIN']);
  protected readonly choixStatuts = options('CREEE', 'VALIDEE', 'COMMANDEE', 'REJETEE');
  protected readonly statuts = signal(['CREEE', 'VALIDEE']);
  protected readonly page = signal(0);
  /** Demandes à commander ensemble : identifiant et fournisseur. */
  protected readonly selection = signal(new Map<number, number>());
  private readonly fournisseurChoisi = computed(() => this.selection().values().next().value);
  protected readonly liste = lecturePage<DemandeAchat>(
    () => 'demandes-achat',
    () => ({
      statut: this.statuts(),
      page: this.page(),
    }),
  );

  /** Une commande ne regroupe que des demandes du même fournisseur. */
  protected autreFournisseur(demande: DemandeAchat): boolean {
    const choisi = this.fournisseurChoisi();
    return choisi !== undefined && choisi !== demande.fournisseurId;
  }

  protected choisir(demande: DemandeAchat, choisie: boolean): void {
    this.selection.update((actuelle) => {
      const nouvelle = new Map(actuelle);
      if (choisie) {
        nouvelle.set(demande.id, demande.fournisseurId);
      } else {
        nouvelle.delete(demande.id);
      }
      return nouvelle;
    });
  }

  protected async commander(): Promise<void> {
    if (
      await this.api.executer(
        () =>
          this.api.envoyer('POST', 'commandes', {
            demandeAchatIds: [...this.selection().keys()],
          }),
        'Commande envoyée au fournisseur.',
      )
    ) {
      void this.router.navigate(['/achats/commandes']);
    }
  }

  protected async creer(): Promise<void> {
    const valeurs = await this.dialogues.demander<{ pieceId: number; quantite: number }>({
      titre: "Nouvelle demande d'achat",
      action: 'Créer',
      valeurs: { quantite: 1 },
      champs: [
        {
          cle: 'pieceId',
          libelle: 'Pièce',
          type: 'recherche',
          choix: this.referentiel.choixPieces(),
        },
        { cle: 'quantite', libelle: 'Quantité', type: 'nombre', min: 1 },
      ],
    });
    const piece = valeurs && this.referentiel.fichePiece(valeurs.pieceId);
    if (piece) {
      await this.agir(
        () =>
          this.api.envoyer('POST', 'demandes-achat', {
            ...valeurs,
            fournisseurId: piece.fournisseurId,
            prixUnitaire: piece.prixUnitaire,
            delaiApproJours: piece.delaiAppro,
          }),
        "Demande d'achat créée.",
      );
    }
  }

  protected valider(demande: DemandeAchat): Promise<void> {
    return this.demanderQuantite(demande, 'VALIDER', 'Valider', 'Demande validée.');
  }

  protected modifier(demande: DemandeAchat): Promise<void> {
    return this.demanderQuantite(demande, 'MODIFIER', 'Modifier', 'Demande modifiée.');
  }

  private async demanderQuantite(
    demande: DemandeAchat,
    action: string,
    bouton: string,
    reussite: string,
  ) {
    const valeurs = await this.dialogues.demander({
      titre: `${bouton} la demande n° ${demande.id}`,
      action: bouton,
      valeurs: { quantite: demande.quantite },
      champs: [{ cle: 'quantite', libelle: 'Quantité', type: 'nombre', min: 1 }],
    });
    if (valeurs) {
      await this.agir(
        () => this.api.envoyer('PATCH', `demandes-achat/${demande.id}`, { action, ...valeurs }),
        reussite,
      );
    }
  }

  protected async rejeter(demande: DemandeAchat): Promise<void> {
    const valeurs = await this.dialogues.demander({
      titre: `Rejeter la demande n° ${demande.id}`,
      action: 'Rejeter',
      champs: [{ cle: 'motifRejet', libelle: 'Motif', type: 'zone' }],
    });
    if (valeurs) {
      await this.agir(
        () =>
          this.api.envoyer('PATCH', `demandes-achat/${demande.id}`, {
            action: 'REJETER',
            ...valeurs,
          }),
        'Demande rejetée.',
      );
    }
  }

  private async agir(action: () => Promise<unknown>, reussite: string): Promise<void> {
    if (await this.api.executer(action, reussite)) {
      this.liste.reload();
    }
  }
}
