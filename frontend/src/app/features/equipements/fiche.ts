import { Component, inject, input } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { RouterLink } from '@angular/router';
import { ApiService, lecture } from '../../core/api/api.service';
import { ReferentielService } from '../../core/api/referentiel.service';
import { AuthService } from '../../core/auth/auth.service';
import { Badge } from '../../shared/badge';
import { DialogueService } from '../../shared/dialogue';
import { Etat } from '../../shared/etat';
import { Atelier, Equipement, HistoriquePannes, LigneNomenclature } from '../../shared/modeles';
import { DateMarocPipe } from '../../shared/pipes';
import { champsEquipement } from './formulaire';

@Component({
  imports: [Badge, DateMarocPipe, Etat, MatButtonModule, RouterLink],
  template: `
    <section class="page">
      <app-etat [lecture]="fiche"
        ><ng-template>
          @let e = fiche.value()!;
          <div class="barre">
            <h1>{{ e.code }} — {{ e.designation }}</h1>
            <app-badge [code]="e.statut" />
            @if (peutSignaler && e.statut !== 'ARCHIVE') {
              <a
                mat-stroked-button
                routerLink="/pannes/nouvelle"
                [queryParams]="{ equipement: e.id }"
                >Signaler une panne</a
              >
            }
            @if (peutGerer) {
              <button mat-stroked-button (click)="modifier(e)">Modifier</button>
              @if (e.statut !== 'ARCHIVE') {
                <button mat-stroked-button (click)="archiver(e)">Archiver</button>
              }
            }
          </div>
        </ng-template></app-etat
      >
      <div class="deux-colonnes">
        <div class="carte">
          <h2>Fiche</h2>
          @if (fiche.value(); as e) {
            <dl class="definition">
              <dt>Criticité</dt>
              <dd><app-badge [code]="'CRITICITE_' + e.criticite" /></dd>
              <dt>Site</dt>
              <dd>{{ e.site }}</dd>
              <dt>Atelier</dt>
              <dd>{{ e.atelierNom }}</dd>
              <dt>Fabricant</dt>
              <dd>{{ e.fabricant || '—' }}</dd>
              <dt>Mise en service</dt>
              <dd>{{ e.dateMiseEnService | dateMaroc: 'jour' }}</dd>
            </dl>
          }
        </div>
        <div class="carte">
          <div class="barre">
            <h2>Nomenclature</h2>
            @if (peutGerer) {
              <button mat-stroked-button (click)="ajouterPiece()">Ajouter une pièce</button>
            }
          </div>
          <app-etat
            [lecture]="nomenclature"
            [vide]="!nomenclature.value()?.length && 'Aucune pièce enregistrée.'"
            ><ng-template>
              <div class="defilement">
                <table class="tableau">
                  <thead>
                    <tr>
                      <th>Pièce</th>
                      <th class="nombre">Quantité</th>
                      <th></th>
                    </tr>
                  </thead>
                  <tbody>
                    @for (ligne of nomenclature.value()!; track ligne.id) {
                      <tr>
                        <td>
                          <a [routerLink]="['/magasin/pieces', ligne.pieceId]">{{
                            referentiel.piece(ligne.pieceId)
                          }}</a>
                        </td>
                        <td class="nombre">{{ ligne.quantiteMontee }}</td>
                        <td class="actions">
                          @if (peutGerer) {
                            <button mat-button (click)="retirerPiece(ligne)">Retirer</button>
                          }
                        </td>
                      </tr>
                    }
                  </tbody>
                </table>
              </div>
            </ng-template></app-etat
          >
        </div>
      </div>
      <div class="carte">
        <h2>Historique des pannes</h2>
        <app-etat [lecture]="pannes"
          ><ng-template>
            @if (!pannes.value()!.disponible) {
              <p class="alerte">{{ pannes.value()!.message }}</p>
            } @else if (!pannes.value()!.pannes.length) {
              <p class="message">Aucune panne signalée.</p>
            } @else {
              <div class="defilement">
                <table class="tableau">
                  <thead>
                    <tr>
                      <th>Signalée le</th>
                      <th>Description</th>
                      <th>Gravité</th>
                      <th>Arrêt</th>
                      <th>OT</th>
                      <th>Statut</th>
                    </tr>
                  </thead>
                  <tbody>
                    @for (p of pannes.value()!.pannes; track p.panneId) {
                      <tr>
                        <td>{{ p.dateDeclaration | dateMaroc }}</td>
                        <td>{{ p.description }}</td>
                        <td><app-badge [code]="p.gravite" /></td>
                        <td>{{ p.avecArret ? 'Oui' : 'Non' }}</td>
                        <td>
                          <a [routerLink]="['/ot', p.otId]">{{ p.otNumero }}</a>
                        </td>
                        <td><app-badge [code]="p.otStatut" /></td>
                      </tr>
                    }
                  </tbody>
                </table>
              </div>
            }</ng-template
        ></app-etat>
      </div>
    </section>
  `,
})
export class FicheEquipement {
  readonly id = input.required<string>();
  private readonly api = inject(ApiService);
  private readonly auth = inject(AuthService);
  private readonly dialogues = inject(DialogueService);
  protected readonly referentiel = inject(ReferentielService);
  protected readonly peutGerer = this.auth.aUnDesRoles(['RESP_MAINTENANCE', 'ADMIN']);
  protected readonly peutSignaler = this.auth.aUnDesRoles([
    'TECHNICIEN',
    'RESP_MAINTENANCE',
    'ADMIN',
  ]);
  private readonly chemin = () => `equipements/${this.id()}`;
  protected readonly fiche = lecture<Equipement>(this.chemin);
  protected readonly nomenclature = lecture<LigneNomenclature[]>(
    () => `${this.chemin()}/nomenclature`,
  );
  protected readonly pannes = lecture<HistoriquePannes>(() => `${this.chemin()}/pannes`);

  protected async modifier(equipement: Equipement): Promise<void> {
    const ateliers = await this.api.lire<Atelier[]>('ateliers');
    const valeurs = await this.dialogues.demander({
      titre: `Modifier ${equipement.code}`,
      champs: champsEquipement(ateliers),
      valeurs: { ...equipement },
    });
    if (
      valeurs &&
      (await this.api.executer(
        () =>
          this.api.envoyer('PUT', this.chemin(), {
            ...valeurs,
            dateMiseEnService: valeurs['dateMiseEnService'] || null,
          }),
        'Équipement modifié.',
      ))
    ) {
      this.fiche.reload();
      this.referentiel.rafraichir();
    }
  }

  protected async archiver(equipement: Equipement): Promise<void> {
    if (
      (await this.dialogues.confirmer(
        `Archiver ${equipement.code}`,
        'Un équipement archivé ne peut plus recevoir de panne et ne compte plus dans les calculs.',
        'Archiver',
      )) &&
      (await this.api.executer(
        () => this.api.envoyer('PATCH', `${this.chemin()}/archivage`),
        'Équipement archivé.',
      ))
    ) {
      this.fiche.reload();
      this.referentiel.rafraichir();
    }
  }

  protected async ajouterPiece(): Promise<void> {
    const valeurs = await this.dialogues.demander({
      titre: 'Ajouter une pièce',
      action: 'Ajouter',
      valeurs: { quantiteMontee: 1 },
      champs: [
        {
          cle: 'pieceId',
          libelle: 'Pièce du catalogue',
          type: 'recherche',
          choix: this.referentiel.choixPieces(),
        },
        { cle: 'quantiteMontee', libelle: 'Quantité montée', type: 'nombre', min: 1 },
      ],
    });
    if (
      valeurs &&
      (await this.api.executer(
        () => this.api.envoyer('POST', `${this.chemin()}/nomenclature`, valeurs),
        'Pièce ajoutée.',
      ))
    ) {
      this.nomenclature.reload();
    }
  }

  protected async retirerPiece(ligne: LigneNomenclature): Promise<void> {
    if (
      (await this.dialogues.confirmer(
        'Retirer la pièce',
        `${this.referentiel.piece(ligne.pieceId)} ne sera plus proposée pour cet équipement.`,
        'Retirer',
      )) &&
      (await this.api.executer(
        () => this.api.envoyer('DELETE', `${this.chemin()}/nomenclature/${ligne.id}`),
        'Pièce retirée.',
      ))
    ) {
      this.nomenclature.reload();
    }
  }
}
