import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, input, linkedSignal, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatSnackBar } from '@angular/material/snack-bar';
import { Router } from '@angular/router';
import { ApiService } from '../../core/api/api.service';
import { ReferentielService } from '../../core/api/referentiel.service';
import { AuthService } from '../../core/auth/auth.service';
import { messageErreur } from '../../core/erreurs/message-erreur';
import { DialogueService } from '../../shared/dialogue';
import { options } from '../../shared/libelles';
import { OtResume } from '../../shared/modeles';

/** Formulaire rapide, utilisable sur tablette. */
@Component({
  imports: [
    FormsModule,
    MatButtonModule,
    MatButtonToggleModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
  ],
  template: `
    <section class="page etroite">
      <h1>Signaler une panne</h1>
      <form class="carte formulaire" (ngSubmit)="signaler()">
        <mat-form-field>
          <mat-label>Équipement</mat-label>
          <mat-select
            name="equipement"
            [ngModel]="equipementId()"
            (ngModelChange)="equipementId.set($event)"
            required
          >
            @for (o of referentiel.choixEquipements(); track o.valeur) {
              <mat-option [value]="o.valeur">{{ o.libelle }}</mat-option>
            }
          </mat-select>
        </mat-form-field>
        <mat-form-field>
          <mat-label>Que se passe-t-il ?</mat-label>
          <textarea
            matInput
            name="description"
            rows="4"
            maxlength="2000"
            [ngModel]="description()"
            (ngModelChange)="description.set($event)"
            required
          ></textarea>
        </mat-form-field>
        <span id="gravite">Gravité</span>
        <mat-button-toggle-group
          name="gravite"
          aria-labelledby="gravite"
          [ngModel]="gravite()"
          (ngModelChange)="gravite.set($event)"
        >
          @for (o of gravites; track o.valeur) {
            <mat-button-toggle [value]="o.valeur">{{ o.libelle }}</mat-button-toggle>
          }
        </mat-button-toggle-group>
        <span id="arret">L'équipement est-il arrêté ?</span>
        <mat-button-toggle-group
          name="arret"
          aria-labelledby="arret"
          [ngModel]="avecArret()"
          (ngModelChange)="avecArret.set($event)"
        >
          <mat-button-toggle [value]="true">Oui, à l'arrêt</mat-button-toggle>
          <mat-button-toggle [value]="false">Non, il fonctionne encore</mat-button-toggle>
        </mat-button-toggle-group>
        <div class="barre">
          <button mat-flat-button type="submit" [disabled]="!complet() || envoi()">
            Signaler la panne
          </button>
        </div>
      </form>
    </section>
  `,
  styles: `
    .etroite {
      max-width: 640px;
    }
    .formulaire {
      gap: 14px;
    }
  `,
})
export class SignalerPanne {
  /** Équipement choisi d'avance, depuis sa fiche. */
  readonly equipement = input<string>();
  private readonly api = inject(ApiService);
  private readonly auth = inject(AuthService);
  private readonly dialogues = inject(DialogueService);
  private readonly messages = inject(MatSnackBar);
  private readonly router = inject(Router);
  protected readonly referentiel = inject(ReferentielService);
  protected readonly gravites = options('FAIBLE', 'MOYENNE', 'ELEVEE');
  protected readonly equipementId = linkedSignal(() =>
    this.equipement() ? Number(this.equipement()) : null,
  );
  protected readonly description = signal('');
  protected readonly gravite = signal('MOYENNE');
  protected readonly avecArret = signal<boolean | null>(null);
  protected readonly envoi = signal(false);
  protected readonly complet = computed(
    () =>
      this.equipementId() !== null && this.description().trim() !== '' && this.avecArret() !== null,
  );

  protected async signaler(confirmer = false): Promise<void> {
    this.envoi.set(true);
    try {
      const { ot } = await this.api.envoyer<{ ot: OtResume }>(
        'POST',
        `pannes?confirmer=${confirmer}`,
        {
          equipementId: this.equipementId(),
          description: this.description(),
          gravite: this.gravite(),
          avecArret: this.avecArret(),
        },
        true,
      );
      this.api.annoncer(`Panne signalée : ${ot.numero} créé.`);
      // Un technicien ne voit un OT qu'une fois affecté
      const voitTout = this.auth.aUnDesRoles(['RESP_MAINTENANCE', 'ADMIN']);
      await this.router.navigate(voitTout ? ['/ot', ot.id] : ['/tableau-de-bord']);
    } catch (erreur) {
      await this.traiterRefus(erreur);
    } finally {
      this.envoi.set(false);
    }
  }

  private async traiterRefus(erreur: unknown): Promise<void> {
    if (!(erreur instanceof HttpErrorResponse)) {
      throw erreur;
    }
    if (erreur.error?.code !== 'OT_DEJA_EN_COURS') {
      this.messages.open(messageErreur(erreur), 'Fermer', { duration: 6000 });
      return;
    }
    const autrePanne = await this.dialogues.confirmer(
      'Un OT est déjà en cours',
      `${erreur.error.message} S'il s'agit de la même panne, annulez. Sinon, créez un second OT.`,
      "C'est une autre panne",
    );
    if (autrePanne) {
      await this.signaler(true);
    }
  }
}
