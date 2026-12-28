import { Component, computed, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { RouterLink } from '@angular/router';
import { lecture, lecturePage } from '../../core/api/api.service';
import { ReferentielService } from '../../core/api/referentiel.service';
import { AuthService } from '../../core/auth/auth.service';
import { Badge } from '../../shared/badge';
import { Etat } from '../../shared/etat';
import { DemandeAchat, IndicateursStock, OtResume, Piece, TempsArret } from '../../shared/modeles';
import { DirhamsPipe, DureePipe, TauxPipe } from '../../shared/pipes';
import { ceMois, moisCourant } from './periodes';

const EN_COURS = ['CREE', 'PLANIFIE', 'EN_DIAGNOSTIC', 'EN_ATTENTE_PIECE', 'EN_REPARATION'];

/** Contenu selon le rôle : le technicien voit ses OT, le responsable les arrêts, le magasinier le stock. */
@Component({
  imports: [Badge, DirhamsPipe, DureePipe, Etat, MatButtonModule, RouterLink, TauxPipe],
  template: `
    <section class="page">
      <h1>Bonjour {{ nom }}</h1>
      @if (voitOt) {
        <div class="grille">
          <a class="carte indicateur" [routerLink]="lienOt">
            <span class="legende">{{ technicien ? 'Mes OT en cours' : 'OT en cours' }}</span>
            <span class="valeur">{{ ots.value()?.page?.totalElements ?? '—' }}</span>
          </a>
          <div class="carte indicateur">
            <span class="legende">En attente de pièce</span>
            <span class="valeur">{{ enAttente() }}</span>
          </div>
          <div class="carte indicateur">
            <span class="legende">Temps d'arrêt du mois</span>
            <span class="valeur">{{ arrets.value()?.global?.totalMinutes | duree }}</span>
          </div>
          <div class="carte indicateur">
            <span class="legende">Part d'attente de pièce</span>
            <span class="valeur">{{ arrets.value()?.global?.partAttentePiece | taux }}</span>
          </div>
        </div>
        <div class="carte">
          <h2>{{ technicien ? 'Mes OT les plus urgents' : 'OT les plus urgents' }}</h2>
          <app-etat [lecture]="ots" [vide]="!ots.value()?.content?.length && 'Aucun OT en cours.'"
            ><ng-template>
              <div class="defilement">
                <table class="tableau">
                  <thead>
                    <tr>
                      <th>OT</th>
                      <th>Équipement</th>
                      <th>Priorité</th>
                      <th>Statut</th>
                    </tr>
                  </thead>
                  <tbody>
                    @for (ot of ots.value()!.content.slice(0, 5); track ot.id) {
                      <tr>
                        <td>
                          <a [routerLink]="['/ot', ot.id]">{{ ot.numero }}</a>
                        </td>
                        <td>{{ referentiel.equipement(ot.equipementId) }}</td>
                        <td><app-badge [code]="'PRIORITE_' + ot.priorite" /></td>
                        <td><app-badge [code]="ot.statut" /></td>
                      </tr>
                    }
                  </tbody>
                </table>
              </div> </ng-template
          ></app-etat>
        </div>
      }
      @if (voitStock) {
        <div class="grille">
          <a class="carte indicateur" routerLink="/magasin/stock">
            <span class="legende">Pièces sous le seuil min</span>
            <span class="valeur">{{ sousSeuil.value()?.page?.totalElements ?? '—' }}</span>
          </a>
          <a class="carte indicateur" routerLink="/achats/demandes">
            <span class="legende">Demandes d'achat à valider</span>
            <span class="valeur">{{ aValider.value()?.page?.totalElements ?? '—' }}</span>
          </a>
          <div class="carte indicateur">
            <span class="legende">Valeur du stock</span>
            <span class="valeur">{{ stock.value()?.valeurStock | dh }}</span>
          </div>
          <div class="carte indicateur">
            <span class="legende">Valeur immobilisée</span>
            <span class="valeur">{{ stock.value()?.valeurImmobilisee | dh }}</span>
          </div>
        </div>
      }
      @if (peutSignaler) {
        <div><a mat-flat-button routerLink="/pannes/nouvelle">Signaler une panne</a></div>
      }
    </section>
  `,
  styles: `
    a.indicateur {
      color: inherit;
      text-decoration: none;
    }
  `,
})
export class TableauDeBord {
  private readonly auth = inject(AuthService);
  protected readonly referentiel = inject(ReferentielService);
  protected readonly nom = this.auth.nomAffiche();
  protected readonly technicien = !this.auth.aUnDesRoles(['RESP_MAINTENANCE', 'ADMIN']);
  protected readonly voitOt = this.auth.aUnDesRoles(['TECHNICIEN', 'RESP_MAINTENANCE', 'ADMIN']);
  protected readonly voitStock = this.auth.aUnDesRoles(['MAGASINIER', 'ADMIN']);
  protected readonly peutSignaler = this.voitOt;
  protected readonly lienOt = this.technicien ? '/mes-ot' : '/ot';
  protected readonly ots = lecturePage<OtResume>(
    () => (this.voitOt ? 'ot' : undefined),
    () => ({ statut: EN_COURS, size: 200 }),
  );
  protected readonly arrets = lecture<TempsArret>(
    () => (this.voitOt ? 'analytics/temps-arret' : undefined),
    () => ceMois(),
  );
  protected readonly sousSeuil = lecturePage<Piece>(
    () => (this.voitStock ? 'pieces' : undefined),
    () => ({ sousSeuilMin: true, size: 1 }),
  );
  protected readonly aValider = lecturePage<DemandeAchat>(
    () => (this.voitStock ? 'demandes-achat' : undefined),
    () => ({ statut: ['CREEE'], size: 1 }),
  );
  protected readonly stock = lecture<IndicateursStock>(
    () => (this.voitStock ? 'analytics/stock' : undefined),
    () => ({ debut: moisCourant(), fin: moisCourant() }),
  );
  protected readonly enAttente = computed(
    () => this.ots.value()?.content.filter((ot) => ot.statut === 'EN_ATTENTE_PIECE').length ?? '—',
  );
}
