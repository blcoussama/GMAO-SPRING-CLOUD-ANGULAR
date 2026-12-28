import { Injectable, inject, signal } from '@angular/core';
import { MatSnackBar } from '@angular/material/snack-bar';
import { Client } from '@stomp/stompjs';
import { environment } from '../../../environments/environment';
import { Notification } from '../../shared/modeles';
import { ApiService } from '../api/api.service';
import { AuthService } from '../auth/auth.service';

const RECONNEXION_MS = 10_000;

/** Notifications en temps réel : une seule connexion pour toute l'application, ouverte par l'en-tête. */
@Injectable({ providedIn: 'root' })
export class NotificationsService {
  private readonly api = inject(ApiService);
  private readonly auth = inject(AuthService);
  private readonly messages = inject(MatSnackBar);
  private client?: Client;

  readonly nonLues = signal(0);
  /** Dernière notification reçue : l'écran des notifications se relit quand elle change. */
  readonly derniere = signal<Notification | null>(null);

  connecter(): void {
    if (this.client) {
      return;
    }
    void this.compter();
    const client = new Client({
      brokerURL: `${environment.apiUrl.replace(/^http/, 'ws').replace(/\/api$/, '')}/ws/notifications`,
      reconnectDelay: RECONNEXION_MS,
      // Le navigateur ne peut pas ajouter d'en-tête au WebSocket : le jeton est dans la trame CONNECT
      beforeConnect: async () => {
        client.connectHeaders = { Authorization: `Bearer ${await this.auth.jeton()}` };
      },
      onConnect: () => {
        client.subscribe('/user/queue/notifications', (trame) =>
          this.recevoir(JSON.parse(trame.body) as Notification),
        );
      },
    });
    this.client = client;
    client.activate();
  }

  private recevoir(notification: Notification): void {
    this.derniere.set(notification);
    this.messages.open(notification.message, 'Fermer', { duration: 6000 });
    void this.compter();
  }

  async compter(): Promise<void> {
    try {
      this.nonLues.set(
        (await this.api.lire<{ nonLues: number }>('notifications/moi/compteur')).nonLues,
      );
    } catch {
      // Le compteur garde sa dernière valeur ; l'intercepteur a déjà affiché l'erreur
    }
  }

  async marquerLue(notification: Notification): Promise<void> {
    await this.api.envoyer('PATCH', `notifications/${notification.id}/lu`);
    await this.compter();
  }
}
