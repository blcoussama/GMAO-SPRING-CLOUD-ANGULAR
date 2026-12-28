import { Component, computed, input } from '@angular/core';
import { LIBELLES } from './libelles';

/** Statut, priorité ou criticité : libellé en français, sur un fond qui en donne le ton. */
@Component({
  selector: 'app-badge',
  template: `{{ libelle().libelle }}`,
  host: { class: 'badge', '[class]': '"badge " + libelle().ton' },
})
export class Badge {
  readonly code = input.required<string>();
  protected readonly libelle = computed(
    () => LIBELLES[this.code()] ?? { libelle: this.code(), ton: 'neutre' as const },
  );
}
