import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { ApiService, lecturePage } from '../../core/api/api.service';
import { ReferentielService } from '../../core/api/referentiel.service';
import { Badge } from '../../shared/badge';
import { DialogueService } from '../../shared/dialogue';
import { Etat } from '../../shared/etat';
import { Commande } from '../../shared/modeles';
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
    Pagination,
  ],
  template: `
    <section class="page">
      <div class="barre">
        <h1>Commandes et réceptions</h1>
        <mat-checkbox [ngModel]="enRetard()" (ngModelChange)="enRetard.set($event); page.set(0)"
          >En retard seulement</mat-checkbox
        >
        <button mat-stroked-button (click)="liste.reload()">Actualiser</button>
      </div>
      <app-etat [lecture]="liste" [vide]="!liste.value()?.content?.length && 'Aucune commande.'"
        ><ng-template>
          @for (c of liste.value()!.content; track c.id) {
            <article class="carte espacee">
              <div class="barre">
                <h2>{{ c.numero }} — {{ referentiel.fournisseur(c.fournisseurId) }}</h2>
                @if (c.enRetard) {
                  <span class="badge danger">En retard</span>
                }
                <app-badge [code]="c.statut" />
                @if (c.statut === 'CONFIRMEE' || c.statut === 'PARTIELLEMENT_RECUE') {
                  <button mat-flat-button (click)="recevoir(c)">Enregistrer une réception</button>
                }
                @if (c.statut !== 'RECUE' && c.statut !== 'ANNULEE') {
                  <button mat-button (click)="annuler(c)">Annuler</button>
                }
              </div>
              <span class="discret">
                Envoyée le {{ c.dateCommande | dateMaroc }} ·
                {{
                  c.dateLivraisonPrevue
                    ? 'livraison prévue le '
                    : 'en attente de confirmation du fournisseur'
                }}
                @if (c.dateLivraisonPrevue) {
                  {{ c.dateLivraisonPrevue | dateMaroc: 'jour' }}
                }
              </span>
              <div class="defilement">
                <table class="tableau">
                  <thead>
                    <tr>
                      <th>Pièce</th>
                      <th class="nombre">Commandée</th>
                      <th class="nombre">Reçue</th>
                      <th class="nombre">Montant</th>
                    </tr>
                  </thead>
                  <tbody>
                    @for (l of c.lignes; track l.pieceId) {
                      <tr>
                        <td>{{ referentiel.piece(l.pieceId) }}</td>
                        <td class="nombre">{{ l.quantite }}</td>
                        <td class="nombre">{{ l.quantiteRecue }}</td>
                        <td class="nombre">{{ l.quantite * l.prixUnitaire | dh }}</td>
                      </tr>
                    }
                  </tbody>
                </table>
              </div>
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
export class Commandes {
  private readonly api = inject(ApiService);
  private readonly dialogues = inject(DialogueService);
  protected readonly referentiel = inject(ReferentielService);
  protected readonly enRetard = signal(false);
  protected readonly page = signal(0);
  protected readonly liste = lecturePage<Commande>(
    () => 'commandes',
    () => ({
      enRetard: this.enRetard() || null,
      page: this.page(),
      size: 10,
    }),
  );

  protected async recevoir(commande: Commande): Promise<void> {
    const attendues = commande.lignes.filter((l) => l.quantite > l.quantiteRecue);
    const valeurs = await this.dialogues.demander<Record<string, number | null>>({
      titre: `Réception de ${commande.numero}`,
      action: 'Enregistrer',
      texte: 'Pour une livraison partielle, corrigez les quantités ; 0 si une pièce manque.',
      champs: attendues.map((l) => ({
        cle: String(l.pieceId),
        libelle: this.referentiel.piece(l.pieceId),
        type: 'nombre',
        min: 0,
        max: l.quantite - l.quantiteRecue,
        facultatif: true,
        aide: `Attendue : ${l.quantite - l.quantiteRecue}`,
      })),
      valeurs: Object.fromEntries(attendues.map((l) => [l.pieceId, l.quantite - l.quantiteRecue])),
    });
    const lignes = Object.entries(valeurs ?? {})
      .filter(([, quantite]) => !!quantite)
      .map(([pieceId, quantite]) => ({ pieceId: Number(pieceId), quantiteRecue: quantite }));
    if (
      lignes.length > 0 &&
      (await this.api.executer(
        () => this.api.envoyer('POST', `commandes/${commande.id}/receptions`, { lignes }),
        'Réception enregistrée : les pièces entrent en stock.',
      ))
    ) {
      this.liste.reload();
    }
  }

  protected async annuler(commande: Commande): Promise<void> {
    const valeurs = await this.dialogues.demander({
      titre: `Annuler ${commande.numero}`,
      action: 'Annuler la commande',
      texte: 'Les quantités non reçues ne seront plus attendues.',
      champs: [{ cle: 'motif', libelle: 'Motif', type: 'zone', facultatif: true }],
    });
    if (
      valeurs &&
      (await this.api.executer(
        () => this.api.envoyer('POST', `commandes/${commande.id}/annulation`, valeurs),
        'Commande annulée.',
      ))
    ) {
      this.liste.reload();
    }
  }
}
