import { Component, Injectable, inject, signal } from '@angular/core';
import { FormsModule, NgForm } from '@angular/forms';
import { MatAutocompleteModule } from '@angular/material/autocomplete';
import { MatButtonModule } from '@angular/material/button';
import { MatCheckboxModule } from '@angular/material/checkbox';
import {
  MAT_DIALOG_DATA,
  MatDialog,
  MatDialogModule,
  MatDialogRef,
} from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { firstValueFrom } from 'rxjs';

export interface Choix {
  valeur: string | number;
  libelle: string;
}

/** recherche : liste longue, filtrée en tapant quelques lettres. */
export interface Champ {
  cle: string;
  libelle: string;
  type?:
    | 'texte'
    | 'email'
    | 'zone'
    | 'nombre'
    | 'date'
    | 'case'
    | 'choix'
    | 'choix-multiple'
    | 'recherche';
  facultatif?: boolean;
  min?: number;
  max?: number;
  choix?: readonly Choix[];
  aide?: string;
}

export interface Formulaire {
  titre: string;
  texte?: string;
  champs?: readonly Champ[];
  valeurs?: Record<string, unknown>;
  action?: string;
}

const MAX_PROPOSITIONS = 50;

/** Boîte de dialogue commune : formulaire court, ou simple confirmation. */
@Component({
  imports: [
    FormsModule,
    MatAutocompleteModule,
    MatButtonModule,
    MatCheckboxModule,
    MatDialogModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
  ],
  template: `
    <h2 mat-dialog-title>{{ donnees.titre }}</h2>
    <form #formulaire="ngForm" (ngSubmit)="valider(formulaire)">
      <mat-dialog-content class="formulaire">
        @if (donnees.texte) {
          <p>{{ donnees.texte }}</p>
        }
        @for (champ of champs; track champ.cle) {
          @if (champ.type === 'case') {
            <mat-checkbox [name]="champ.cle" [(ngModel)]="valeurs[champ.cle]">{{
              champ.libelle
            }}</mat-checkbox>
          } @else {
            <mat-form-field subscriptSizing="dynamic">
              <mat-label>{{ champ.libelle }}</mat-label>
              @switch (champ.type) {
                @case ('zone') {
                  <textarea
                    matInput
                    rows="4"
                    [name]="champ.cle"
                    [(ngModel)]="valeurs[champ.cle]"
                    [required]="!champ.facultatif"
                    [maxlength]="champ.max ?? 1000"
                  ></textarea>
                }
                @case ('choix') {
                  <mat-select
                    [name]="champ.cle"
                    [(ngModel)]="valeurs[champ.cle]"
                    [required]="!champ.facultatif"
                  >
                    @for (option of champ.choix; track option.valeur) {
                      <mat-option [value]="option.valeur">{{ option.libelle }}</mat-option>
                    }
                  </mat-select>
                }
                @case ('choix-multiple') {
                  <mat-select
                    multiple
                    [name]="champ.cle"
                    [(ngModel)]="valeurs[champ.cle]"
                    [required]="!champ.facultatif"
                  >
                    @for (option of champ.choix; track option.valeur) {
                      <mat-option [value]="option.valeur">{{ option.libelle }}</mat-option>
                    }
                  </mat-select>
                }
                @case ('recherche') {
                  <input
                    matInput
                    [name]="champ.cle"
                    [(ngModel)]="valeurs[champ.cle]"
                    [matAutocomplete]="liste"
                    (input)="chercher($event)"
                    (focus)="recherche.set('')"
                    [required]="!champ.facultatif"
                  />
                  <mat-autocomplete #liste="matAutocomplete" [displayWith]="afficher(champ)">
                    @for (option of proposer(champ); track option.valeur) {
                      <mat-option [value]="option.valeur">{{ option.libelle }}</mat-option>
                    }
                  </mat-autocomplete>
                }
                @case ('nombre') {
                  <input
                    matInput
                    type="number"
                    step="any"
                    [name]="champ.cle"
                    [(ngModel)]="valeurs[champ.cle]"
                    [required]="!champ.facultatif"
                    [min]="champ.min ?? null"
                    [max]="champ.max ?? null"
                  />
                }
                @default {
                  <input
                    matInput
                    [type]="champ.type === 'texte' || !champ.type ? 'text' : champ.type"
                    [name]="champ.cle"
                    [(ngModel)]="valeurs[champ.cle]"
                    [required]="!champ.facultatif"
                    [email]="champ.type === 'email'"
                  />
                }
              }
              @if (champ.aide) {
                <mat-hint>{{ champ.aide }}</mat-hint>
              }
              <mat-error>{{ erreur(champ) }}</mat-error>
            </mat-form-field>
          }
        }
      </mat-dialog-content>
      <mat-dialog-actions align="end">
        <button mat-button type="button" mat-dialog-close>Annuler</button>
        <button mat-flat-button type="submit">{{ donnees.action ?? 'Enregistrer' }}</button>
      </mat-dialog-actions>
    </form>
  `,
})
export class DialogueFormulaire {
  protected readonly donnees = inject<Formulaire>(MAT_DIALOG_DATA);
  private readonly dialogue =
    inject<MatDialogRef<DialogueFormulaire, Record<string, unknown>>>(MatDialogRef);
  protected readonly champs = this.donnees.champs ?? [];
  protected readonly valeurs: Record<string, unknown> = { ...this.donnees.valeurs };
  protected readonly recherche = signal('');

  protected chercher(evenement: Event): void {
    this.recherche.set((evenement.target as HTMLInputElement).value);
  }

  protected proposer(champ: Champ): readonly Choix[] {
    const texte = this.recherche().toLowerCase();
    return (champ.choix ?? [])
      .filter((option) => option.libelle.toLowerCase().includes(texte))
      .slice(0, MAX_PROPOSITIONS);
  }

  protected afficher = (champ: Champ) => (valeur: unknown) =>
    champ.choix?.find((option) => option.valeur === valeur)?.libelle ?? String(valeur ?? '');

  protected erreur(champ: Champ): string {
    if (champ.type === 'email') {
      return 'Adresse e-mail attendue.';
    }
    return champ.min !== undefined
      ? `Valeur attendue : au moins ${champ.min}.`
      : 'Ce champ est obligatoire.';
  }

  protected valider(formulaire: NgForm): void {
    // Un texte tapé sans choisir une proposition n'est pas un choix
    for (const champ of this.champs.filter((c) => c.type === 'recherche')) {
      const valeur = this.valeurs[champ.cle];
      if (valeur && !champ.choix?.some((option) => option.valeur === valeur)) {
        formulaire.controls[champ.cle].setErrors({ inconnu: true });
      }
    }
    formulaire.form.markAllAsTouched();
    if (formulaire.valid) {
      this.dialogue.close(this.valeurs);
    }
  }
}

@Injectable({ providedIn: 'root' })
export class DialogueService {
  private readonly dialogues = inject(MatDialog);

  /** Valeurs saisies, ou undefined si l'utilisateur annule. */
  // eslint-disable-next-line @typescript-eslint/no-explicit-any
  demander<T = Record<string, any>>(formulaire: Formulaire): Promise<T | undefined> {
    const dialogue = this.dialogues.open(DialogueFormulaire, { data: formulaire, width: '520px' });
    return firstValueFrom(dialogue.afterClosed()) as Promise<T | undefined>;
  }

  async confirmer(titre: string, texte: string, action: string): Promise<boolean> {
    return (await this.demander({ titre, texte, action })) !== undefined;
  }
}
