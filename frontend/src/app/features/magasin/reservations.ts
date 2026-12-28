import { Component, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { RouterLink } from '@angular/router';
import { ApiService, lecturePage } from '../../core/api/api.service';
import { Badge } from '../../shared/badge';
import { DialogueService } from '../../shared/dialogue';
import { Etat } from '../../shared/etat';
import { Page, Reservation } from '../../shared/modeles';
import { Pagination } from '../../shared/pagination';
import { DateMarocPipe } from '../../shared/pipes';

@Component({
  imports: [Badge, DateMarocPipe, Etat, MatButtonModule, Pagination, RouterLink],
  template: `
    <section class="page">
      <h1>Réservations à préparer</h1>
      <app-etat
        [lecture]="liste"
        [vide]="!liste.value()?.content?.length && 'Aucune pièce à préparer.'"
        ><ng-template>
          <div class="carte defilement">
            <table class="tableau">
              <thead>
                <tr>
                  <th>Priorité</th>
                  <th>OT</th>
                  <th>Pièce</th>
                  <th class="nombre">À sortir</th>
                  <th class="nombre">Manquante</th>
                  <th>Demandée le</th>
                  <th>État</th>
                  <th></th>
                </tr>
              </thead>
              <tbody>
                @for (r of liste.value()!.content; track r.id) {
                  <tr>
                    <td><app-badge [code]="'PRIORITE_' + r.priorite" /></td>
                    <td>
                      <a [routerLink]="['/ot', r.otId]">n° {{ r.otId }}</a>
                    </td>
                    <td>
                      <a [routerLink]="['/magasin/pieces', r.pieceId]"
                        >{{ r.pieceReference }} — {{ r.pieceDesignation }}</a
                      >
                    </td>
                    <td class="nombre">{{ r.quantiteReservee - r.quantiteSortie }}</td>
                    <td class="nombre">{{ r.quantiteManquante }}</td>
                    <td>{{ r.dateDemande | dateMaroc }}</td>
                    <td><app-badge [code]="r.statut" /></td>
                    <td class="actions">
                      <button mat-flat-button (click)="sortir(r)">Sortir</button>
                      @if (r.priorite > 1) {
                        <button mat-button (click)="transferer(r)">Transférer</button>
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
export class ReservationsAPreparer {
  private readonly api = inject(ApiService);
  private readonly dialogues = inject(DialogueService);
  protected readonly page = signal(0);
  protected readonly liste = lecturePage<Reservation>(
    () => 'reservations',
    () => ({
      aPreparer: true,
      page: this.page(),
    }),
  );

  protected async sortir(reservation: Reservation): Promise<void> {
    const valeurs = await this.dialogues.demander({
      titre: `Sortir ${reservation.pieceReference}`,
      action: 'Sortir',
      texte: `Pour l'OT n° ${reservation.otId}. Un motif est obligatoire pour sortir plus que la quantité réservée.`,
      champs: [
        { cle: 'quantite', libelle: 'Quantité remise', type: 'nombre', min: 1 },
        { cle: 'motif', libelle: 'Motif', type: 'zone', facultatif: true },
      ],
      valeurs: { quantite: reservation.quantiteReservee - reservation.quantiteSortie },
    });
    if (
      valeurs &&
      (await this.api.executer(
        () => this.api.envoyer('POST', `reservations/${reservation.id}/sorties`, valeurs),
        'Sortie enregistrée.',
      ))
    ) {
      this.liste.reload();
    }
  }

  protected async transferer(source: Reservation): Promise<void> {
    const attentes = await this.api.lire<Page<Reservation>>('reservations', {
      pieceId: source.pieceId,
      statut: ['PARTIELLE'],
      size: 200,
    });
    const cibles = attentes.content.filter((r) => r.priorite < source.priorite);
    if (cibles.length === 0) {
      this.api.annoncer("Aucun OT plus prioritaire n'attend cette pièce.");
      return;
    }
    const valeurs = await this.dialogues.demander({
      titre: `Transférer ${source.pieceReference}`,
      action: 'Transférer',
      valeurs: { quantite: 1 },
      texte: `L'OT n° ${source.otId} perdra ces pièces et repassera en attente.`,
      champs: [
        {
          cle: 'reservationCibleId',
          libelle: 'Vers',
          type: 'choix',
          choix: cibles.map((r) => ({
            valeur: r.id,
            libelle: `OT n° ${r.otId} – priorité ${r.priorite}, manque ${r.quantiteManquante}`,
          })),
        },
        { cle: 'quantite', libelle: 'Quantité', type: 'nombre', min: 1 },
      ],
    });
    if (
      valeurs &&
      (await this.api.executer(
        () => this.api.envoyer('POST', `reservations/${source.id}/transfert`, valeurs),
        'Transfert enregistré.',
      ))
    ) {
      this.liste.reload();
    }
  }
}
