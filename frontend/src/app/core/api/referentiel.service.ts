import { Injectable, computed, inject } from '@angular/core';
import { Equipement, Fournisseur, Piece, Technicien } from '../../shared/modeles';
import { AuthService } from '../auth/auth.service';
import { lecture, lecturePage } from './api.service';

const TOUT = { size: 1000 };

/** Libellés des équipements, pièces, fournisseurs et techniciens : les API n'échangent que leurs identifiants. */
@Injectable({ providedIn: 'root' })
export class ReferentielService {
  private readonly auth = inject(AuthService);
  private readonly planifie = this.auth.aUnDesRoles(['RESP_MAINTENANCE', 'ADMIN']);
  private readonly achete = this.auth.aUnDesRoles(['MAGASINIER', 'RESP_MAINTENANCE', 'ADMIN']);

  private readonly lectureEquipements = lecturePage<Equipement>(
    () => 'equipements',
    () => TOUT,
  );
  private readonly lecturePieces = lecturePage<Piece>(
    () => 'pieces',
    () => TOUT,
  );
  private readonly lectureFournisseurs = lecturePage<Fournisseur>(
    () => (this.achete ? 'fournisseurs' : undefined),
    () => TOUT,
  );
  private readonly lectureTechniciens = lecture<Technicien[]>(() =>
    this.planifie ? 'techniciens' : undefined,
  );

  readonly equipements = computed(() => contenu(this.lectureEquipements));
  readonly pieces = computed(() => contenu(this.lecturePieces));
  readonly fournisseurs = computed(() => contenu(this.lectureFournisseurs));
  readonly techniciens = computed(() => this.lectureTechniciens.value() ?? []);

  private readonly parEquipement = computed(
    () => new Map(this.equipements().map((e) => [e.id, e])),
  );
  private readonly parPiece = computed(() => new Map(this.pieces().map((p) => [p.id, p])));

  readonly choixEquipements = computed(() =>
    this.equipements()
      .filter((e) => e.statut !== 'ARCHIVE')
      .map((e) => ({ valeur: e.id, libelle: `${e.code} — ${e.designation}` })),
  );
  readonly choixPieces = computed(() =>
    this.pieces().map((p) => ({ valeur: p.id, libelle: `${p.reference} — ${p.designation}` })),
  );
  readonly choixFournisseurs = computed(() =>
    this.fournisseurs().map((f) => ({ valeur: f.id, libelle: f.raisonSociale })),
  );
  readonly choixTechniciens = computed(() =>
    this.techniciens().map((t) => ({ valeur: t.id, libelle: `${t.prenom} ${t.nom}` })),
  );

  equipement(id: number): string {
    const equipement = this.parEquipement().get(id);
    return equipement ? `${equipement.code} — ${equipement.designation}` : `Équipement n° ${id}`;
  }

  piece(id: number): string {
    const piece = this.parPiece().get(id);
    return piece ? `${piece.reference} — ${piece.designation}` : `Pièce n° ${id}`;
  }

  fichePiece(id: number): Piece | undefined {
    return this.parPiece().get(id);
  }

  fournisseur(id: number): string {
    return this.fournisseurs().find((f) => f.id === id)?.raisonSociale ?? `Fournisseur n° ${id}`;
  }

  /** null : changement fait par l'application, sans utilisateur. */
  utilisateur(id: string | null): string {
    if (id === null) {
      return 'Application';
    }
    if (id === this.auth.identifiant()) {
      return 'Vous';
    }
    const technicien = this.techniciens().find((t) => t.id === id);
    return technicien ? `${technicien.prenom} ${technicien.nom}` : 'Autre utilisateur';
  }

  /** À appeler après une création ou une modification. */
  rafraichir(): void {
    this.lectureEquipements.reload();
    this.lecturePieces.reload();
    this.lectureFournisseurs.reload();
  }
}

function contenu<T>(source: { hasValue(): boolean; value(): { content: T[] } | undefined }): T[] {
  return source.hasValue() ? (source.value()?.content ?? []) : [];
}
