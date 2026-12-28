import { Component, effect, inject, signal, untracked } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { ApiService, lecturePage } from '../../core/api/api.service';
import { NotificationsService } from '../../core/notifications/notifications.service';
import { Etat } from '../../shared/etat';
import { Notification } from '../../shared/modeles';
import { Pagination } from '../../shared/pagination';
import { DateMarocPipe } from '../../shared/pipes';

@Component({
  imports: [DateMarocPipe, Etat, FormsModule, MatButtonModule, MatCheckboxModule, Pagination],
  template: `
    <section class="page">
      <div class="barre">
        <h1>Notifications</h1>
        <mat-checkbox [ngModel]="nonLues()" (ngModelChange)="nonLues.set($event); page.set(0)"
          >Non lues seulement</mat-checkbox
        >
      </div>
      <app-etat [lecture]="liste" [vide]="!liste.value()?.content?.length && 'Aucune notification.'"
        ><ng-template>
          <div class="carte">
            @for (n of liste.value()!.content; track n.id) {
              <div class="ligne" [class.nouvelle]="!n.lu">
                <div class="texte">
                  <span>{{ n.message }}</span>
                  <span class="discret">{{ n.dateEnvoi | dateMaroc }}</span>
                </div>
                @if (n.urgente) {
                  <span class="badge danger">Urgente</span>
                }
                @if (!n.lu) {
                  <button mat-button (click)="lire(n)">Marquer comme lue</button>
                }
              </div>
            }
            <app-pagination [page]="liste.value()!.page" (changer)="page.set($event)" />
          </div> </ng-template
      ></app-etat>
    </section>
  `,
  styles: `
    .ligne {
      align-items: center;
      border-bottom: 1px solid var(--mat-sys-outline-variant);
      display: flex;
      gap: 12px;
      padding: 8px 0;
    }
    .texte {
      display: flex;
      flex: 1;
      flex-direction: column;
      gap: 2px;
    }
    .nouvelle .texte > :first-child {
      font-weight: 500;
    }
  `,
})
export class ListeNotifications {
  private readonly api = inject(ApiService);
  private readonly notifications = inject(NotificationsService);
  protected readonly nonLues = signal(false);
  protected readonly page = signal(0);
  protected readonly liste = lecturePage<Notification>(
    () => 'notifications/moi',
    () => ({
      lu: this.nonLues() ? false : null,
      page: this.page(),
    }),
  );

  constructor() {
    effect(() => {
      if (this.notifications.derniere()) {
        untracked(() => this.liste.reload());
      }
    });
  }

  protected async lire(notification: Notification): Promise<void> {
    if (
      await this.api.executer(
        () => this.notifications.marquerLue(notification),
        'Notification lue.',
      )
    ) {
      this.liste.reload();
    }
  }
}
