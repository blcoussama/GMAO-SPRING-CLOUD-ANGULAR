import { Component, computed, inject, input } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { RouterLink } from '@angular/router';
import { ApiService, lecture, lecturePage } from '../../core/api/api.service';
import { ReferentielService } from '../../core/api/referentiel.service';
import { AuthService } from '../../core/auth/auth.service';
import { Badge } from '../../shared/badge';
import { DialogueService } from '../../shared/dialogue';
import { Etat } from '../../shared/etat';
import { OtDetail, Reservation } from '../../shared/modeles';
import { DateMarocPipe, formaterDuree } from '../../shared/pipes';
import { demanderPlanification } from './planification';
import { choisirPieces } from './demande-pieces';

/** Statut suivant proposé au technicien, avec le texte du bouton. */
const SUITE: Record<string, { statut: string; action: string } | undefined> = {
  PLANIFIE: { statut: 'EN_DIAGNOSTIC', action: 'Commencer le diagnostic' },
  EN_DIAGNOSTIC: { statut: 'EN_REPARATION', action: 'Commencer la réparation' },
  EN_ATTENTE_PIECE: { statut: 'EN_REPARATION', action: 'Commencer la réparation' },
  EN_REPARATION: { statut: 'TERMINE', action: "Terminer l'OT" },
};
const FINIS = ['TERMINE', 'CLOTURE', 'ANNULE'];

@Component({
  imports: [Badge, DateMarocPipe, Etat, MatButtonModule, RouterLink],
  template: `
    <section class="page">
      <app-etat [lecture]="lectureOt"
        ><ng-template>
          @let ot = lectureOt.value()!;
          <div class="barre">
            <h1>{{ ot.numero }}</h1>
            @if (preventif()) {
              <app-badge code="PREVENTIF" />
            }
            <app-badge [code]="ot.statut" />
            <app-badge [code]="'PRIORITE_' + ot.priorite" />
          </div> </ng-template
      ></app-etat>
      @if (lectureOt.value(); as ot) {
        <div class="barre boutons">
          @if (peutAvancer && suite(); as s) {
            <button mat-flat-button [disabled]="blocage() !== null" (click)="avancer(s.statut)">
              {{ s.action }}
            </button>
          }
          @if (peutDemanderPieces()) {
            <button mat-stroked-button (click)="demanderPieces()">Demander des pièces</button>
          }
          @if (peutRediger()) {
            <button mat-stroked-button (click)="rediger(ot)">
              {{ ot.compteRendu ? 'Corriger le compte rendu' : 'Saisir le compte rendu' }}
            </button>
          }
          @if (responsable && ot.statut === 'TERMINE' && ot.compteRendu?.statut === 'A_VALIDER') {
            <button mat-flat-button (click)="valider()">Valider et clôturer</button>
            <button mat-stroked-button (click)="renvoyer()">Renvoyer le compte rendu</button>
          }
          @if (responsable && !fini()) {
            <button mat-stroked-button (click)="planifier(ot)">
              {{ ot.technicienIds.length ? 'Réaffecter' : 'Planifier' }}
            </button>
            <button mat-stroked-button (click)="annuler()">Annuler l'OT</button>
          }
        </div>
        @if (peutAvancer && blocage(); as raison) {
          <p class="alerte">{{ raison }}</p>
        }
        <div class="deux-colonnes">
          <div class="carte">
            <h2>{{ preventif() ? 'Intervention prévue' : 'Panne' }}</h2>
            <dl class="definition">
              <dt>Équipement</dt>
              <dd>
                <a [routerLink]="['/equipements', ot.equipementId]">{{
                  referentiel.equipement(ot.equipementId)
                }}</a>
              </dd>
              <dt>Description</dt>
              <dd>{{ ot.description }}</dd>
              @if (ot.panne; as panne) {
                <dt>Gravité</dt>
                <dd><app-badge [code]="panne.gravite" /></dd>
                <dt>Équipement arrêté</dt>
                <dd>{{ panne.avecArret ? 'Oui' : 'Non' }}</dd>
                <dt>Signalée</dt>
                <dd>
                  {{ panne.dateDeclaration | dateMaroc }} par
                  {{ referentiel.utilisateur(panne.declarantId) }}
                </dd>
              }
              <dt>Techniciens</dt>
              <dd>{{ techniciens() }}</dd>
            </dl>
          </div>
          <div class="carte">
            <h2>Compte rendu</h2>
            @if (ot.compteRendu; as cr) {
              <dl class="definition">
                <dt>État</dt>
                <dd><app-badge [code]="cr.statut" /></dd>
                <dt>{{ preventif() ? 'Constat' : 'Cause' }}</dt>
                <dd>{{ cr.cause }}</dd>
                <dt>Actions</dt>
                <dd>{{ cr.actions }}</dd>
                <dt>Saisi le</dt>
                <dd>{{ cr.dateSaisie | dateMaroc }}</dd>
              </dl>
              @if (cr.commentaireRenvoi) {
                <p class="alerte">À corriger : {{ cr.commentaireRenvoi }}</p>
              }
            } @else {
              <p class="message">Pas encore saisi.</p>
            }
          </div>
        </div>
        <div class="carte">
          <h2>Pièces</h2>
          @if (enAttenteEnvoi()) {
            <p class="alerte">
              Le magasin ne répondait pas : une demande de pièces sera renvoyée automatiquement.
            </p>
          }
          <app-etat
            [lecture]="reservations"
            [vide]="!reservations.value()?.content?.length && 'Aucune pièce réservée.'"
            ><ng-template>
              <div class="defilement">
                <table class="tableau">
                  <thead>
                    <tr>
                      <th>Pièce</th>
                      <th class="nombre">Demandée</th>
                      <th class="nombre">Réservée</th>
                      <th class="nombre">Manquante</th>
                      <th class="nombre">Sortie</th>
                      <th>État</th>
                    </tr>
                  </thead>
                  <tbody>
                    @for (r of reservations.value()!.content; track r.id) {
                      <tr>
                        <td>
                          <a [routerLink]="['/magasin/pieces', r.pieceId]"
                            >{{ r.pieceReference }} — {{ r.pieceDesignation }}</a
                          >
                        </td>
                        <td class="nombre">{{ r.quantiteDemandee }}</td>
                        <td class="nombre">{{ r.quantiteReservee }}</td>
                        <td class="nombre">{{ r.quantiteManquante }}</td>
                        <td class="nombre">{{ r.quantiteSortie }}</td>
                        <td><app-badge [code]="r.statut" /></td>
                      </tr>
                    }
                  </tbody>
                </table>
              </div> </ng-template
          ></app-etat>
        </div>
        <div class="carte">
          <h2>Historique</h2>
          <div class="defilement">
            <table class="tableau">
              <thead>
                <tr>
                  <th>Statut</th>
                  <th>Début</th>
                  <th>Durée</th>
                  <th>Par</th>
                  <th>Commentaire</th>
                </tr>
              </thead>
              <tbody>
                @for (h of ot.historique; track h.dateDebut + h.statut) {
                  <tr>
                    <td><app-badge [code]="h.statut" /></td>
                    <td>{{ h.dateDebut | dateMaroc }}</td>
                    <td>{{ duree(h.statut, h.dateDebut, h.dateFin) }}</td>
                    <td>{{ referentiel.utilisateur(h.utilisateurId) }}</td>
                    <td>{{ h.commentaire }}</td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        </div>
      }
    </section>
  `,
})
export class DetailOt {
  readonly id = input.required<string>();
  private readonly api = inject(ApiService);
  private readonly auth = inject(AuthService);
  private readonly dialogues = inject(DialogueService);
  protected readonly referentiel = inject(ReferentielService);
  protected readonly responsable = this.auth.aUnDesRoles(['RESP_MAINTENANCE', 'ADMIN']);
  protected readonly peutAvancer = this.auth.aUnDesRoles([
    'TECHNICIEN',
    'RESP_MAINTENANCE',
    'ADMIN',
  ]);
  private readonly redacteur = this.auth.aUnDesRoles(['TECHNICIEN', 'ADMIN']);
  protected readonly lectureOt = lecture<OtDetail>(() => `ot/${this.id()}`);
  protected readonly reservations = lecturePage<Reservation>(
    () => 'reservations',
    () => ({
      otId: this.id(),
      size: 200,
    }),
  );
  private readonly ot = computed(() => this.lectureOt.value());
  protected readonly suite = computed(() => SUITE[this.ot()?.statut ?? '']);
  protected readonly fini = computed(() => FINIS.includes(this.ot()?.statut ?? ''));
  protected readonly enAttenteEnvoi = computed(
    () => !!this.ot()?.besoins.some((besoin) => besoin.etatEnvoi === 'EN_ATTENTE_ENVOI'),
  );
  protected readonly preventif = computed(() => this.ot()?.type === 'PREVENTIF');
  /** Les pièces d'un OT préventif se préparent avant l'intervention. */
  protected readonly peutDemanderPieces = computed(
    () =>
      ['EN_DIAGNOSTIC', 'EN_REPARATION'].includes(this.ot()?.statut ?? '') ||
      (this.preventif() && this.ot()?.statut === 'PLANIFIE'),
  );
  protected readonly peutRediger = computed(() => {
    const ot = this.ot();
    return (
      this.redacteur &&
      !!ot &&
      (ot.statut === 'EN_REPARATION' ||
        (ot.statut === 'TERMINE' && ot.compteRendu?.statut === 'RENVOYE'))
    );
  });
  /** Ce qui empêche de passer au statut suivant, ou null. */
  protected readonly blocage = computed(() => {
    const ot = this.ot();
    if (this.suite()?.statut === 'EN_REPARATION' && ot?.piecesManquantes) {
      return 'La réparation pourra commencer quand toutes les pièces demandées seront réservées.';
    }
    if (this.suite()?.statut === 'TERMINE' && !ot?.compteRendu) {
      return "Saisissez le compte rendu avant de terminer l'OT.";
    }
    return null;
  });
  protected readonly techniciens = computed(
    () =>
      this.ot()
        ?.technicienIds.map((id) => this.referentiel.utilisateur(id))
        .join(', ') || 'Aucun',
  );

  protected duree(statut: string, debut: string, fin: string | null): string {
    if (!fin && ['CLOTURE', 'ANNULE'].includes(statut)) {
      return '—';
    }
    const minutes = Math.floor(((fin ? Date.parse(fin) : Date.now()) - Date.parse(debut)) / 60_000);
    return formaterDuree(Math.max(0, minutes));
  }

  protected avancer(statut: string): Promise<void> {
    return this.agir('PATCH', 'statut', { statut }, 'Statut mis à jour.');
  }

  protected valider(): Promise<void> {
    return this.agir(
      'POST',
      'validation',
      { decision: 'VALIDER' },
      'Compte rendu validé, OT clôturé.',
    );
  }

  protected async renvoyer(): Promise<void> {
    const valeurs = await this.dialogues.demander({
      titre: 'Renvoyer le compte rendu',
      action: 'Renvoyer',
      champs: [{ cle: 'commentaire', libelle: 'Ce qui est à corriger', type: 'zone', max: 2000 }],
    });
    if (valeurs) {
      await this.agir(
        'POST',
        'validation',
        { decision: 'RENVOYER', ...valeurs },
        'Compte rendu renvoyé au technicien.',
      );
    }
  }

  protected async annuler(): Promise<void> {
    const valeurs = await this.dialogues.demander({
      titre: "Annuler l'OT",
      action: "Annuler l'OT",
      texte: 'Ses pièces réservées seront libérées. Cette action est définitive.',
      champs: [{ cle: 'motif', libelle: 'Motif', type: 'zone' }],
    });
    if (valeurs) {
      await this.agir('POST', 'annulation', valeurs, 'OT annulé.');
    }
  }

  protected async rediger(ot: OtDetail): Promise<void> {
    const valeurs = await this.dialogues.demander({
      titre: 'Compte rendu',
      valeurs: { cause: ot.compteRendu?.cause, actions: ot.compteRendu?.actions },
      champs: [
        {
          cle: 'cause',
          libelle: this.preventif() ? 'Constat' : 'Cause de la panne',
          type: 'zone',
          max: 2000,
        },
        { cle: 'actions', libelle: 'Actions menées et pièces utilisées', type: 'zone', max: 4000 },
      ],
    });
    if (valeurs) {
      await this.agir('PUT', 'compte-rendu', valeurs, 'Compte rendu enregistré.');
    }
  }

  protected async planifier(ot: OtDetail): Promise<void> {
    if (await demanderPlanification(ot, this.api, this.dialogues, this.referentiel)) {
      this.lectureOt.reload();
    }
  }

  protected async demanderPieces(): Promise<void> {
    const lignes = await choisirPieces(this.id(), this.api, this.dialogues, this.referentiel);
    if (lignes) {
      await this.agir('POST', 'besoins-pieces', { lignes }, 'Demande de pièces envoyée.');
    }
  }

  private async agir(
    methode: 'POST' | 'PUT' | 'PATCH',
    action: string,
    corps: unknown,
    reussite: string,
  ) {
    await this.api.executer(
      () => this.api.envoyer(methode, `ot/${this.id()}/${action}`, corps),
      reussite,
    );
    this.lectureOt.reload();
    this.reservations.reload();
  }
}
