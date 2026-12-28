import { Component, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Etat } from './etat';

@Component({
  imports: [Etat],
  template: `
    <app-etat [lecture]="lecture" [vide]="lecture.value()?.length === 0 && 'Aucune pièce.'">
      <ng-template>{{ lecture.value()!.join(', ') }}</ng-template>
    </app-etat>
  `,
})
class Ecran {
  readonly value = signal<string[] | undefined>(undefined);
  readonly erreur = signal<unknown>(undefined);
  readonly lecture = {
    value: this.value,
    isLoading: signal(false),
    error: this.erreur,
    hasValue: () => this.value() !== undefined,
    reload: () => true,
  };
}

describe('Etat', () => {
  async function afficher(valeur: string[] | undefined, erreur?: unknown): Promise<string> {
    const ecran = TestBed.createComponent(Ecran);
    ecran.componentInstance.value.set(valeur);
    ecran.componentInstance.erreur.set(erreur);
    await ecran.whenStable();
    return ecran.nativeElement.textContent.trim();
  }

  it('ne crée pas le contenu tant que les données ne sont pas arrivées', async () => {
    expect(await afficher(undefined)).toBe('');
  });

  it('affiche le contenu, ou le message de liste vide', async () => {
    expect(await afficher(['Joint', 'Filtre'])).toBe('Joint, Filtre');
    expect(await afficher([])).toBe('Aucune pièce.');
  });

  it('propose de réessayer quand le service est indisponible', async () => {
    expect(await afficher(undefined, new Error())).toContain('Réessayer');
  });
});
