/** Ton d'un badge ; le libellé est toujours affiché, la couleur n'est jamais seule à informer. */
export type Ton = 'neutre' | 'info' | 'ok' | 'attention' | 'danger';

export const LIBELLES: Record<string, { libelle: string; ton: Ton }> = {
  // Équipements
  EN_SERVICE: { libelle: 'En service', ton: 'ok' },
  EN_PANNE: { libelle: 'En panne', ton: 'danger' },
  ARCHIVE: { libelle: 'Archivé', ton: 'neutre' },
  // Ordres de travail
  PREVENTIF: { libelle: 'Préventif', ton: 'ok' },
  CREE: { libelle: 'Créé', ton: 'info' },
  PLANIFIE: { libelle: 'Planifié', ton: 'info' },
  EN_DIAGNOSTIC: { libelle: 'En diagnostic', ton: 'info' },
  EN_ATTENTE_PIECE: { libelle: 'En attente pièce', ton: 'attention' },
  EN_REPARATION: { libelle: 'En réparation', ton: 'info' },
  TERMINE: { libelle: 'Terminé', ton: 'ok' },
  CLOTURE: { libelle: 'Clôturé', ton: 'neutre' },
  ANNULE: { libelle: 'Annulé', ton: 'neutre' },
  FAIBLE: { libelle: 'Faible', ton: 'neutre' },
  MOYENNE: { libelle: 'Moyenne', ton: 'info' },
  ELEVEE: { libelle: 'Élevée', ton: 'attention' },
  A_VALIDER: { libelle: 'À valider', ton: 'attention' },
  VALIDE: { libelle: 'Validé', ton: 'ok' },
  RENVOYE: { libelle: 'À corriger', ton: 'attention' },
  EN_ATTENTE_ENVOI: { libelle: "En attente d'envoi", ton: 'attention' },
  ENVOYEE: { libelle: 'Envoyée', ton: 'info' },
  // Réservations
  PARTIELLE: { libelle: 'Partielle', ton: 'attention' },
  COMPLETE: { libelle: 'Complète', ton: 'ok' },
  SORTIE: { libelle: 'Sortie', ton: 'neutre' },
  LIBEREE: { libelle: 'Libérée', ton: 'neutre' },
  // Mouvements
  ENTREE: { libelle: 'Entrée', ton: 'ok' },
  SORTIE_OT: { libelle: 'Sortie pour un OT', ton: 'info' },
  RETOUR: { libelle: 'Retour', ton: 'info' },
  CORRECTION_INVENTAIRE: { libelle: "Correction d'inventaire", ton: 'neutre' },
  RETOUR_FOURNISSEUR: { libelle: 'Retour fournisseur', ton: 'neutre' },
  MISE_AU_REBUT: { libelle: 'Mise au rebut', ton: 'attention' },
  // Achats
  CREEE: { libelle: 'À valider', ton: 'attention' },
  VALIDEE: { libelle: 'Validée', ton: 'info' },
  REJETEE: { libelle: 'Rejetée', ton: 'neutre' },
  COMMANDEE: { libelle: 'Commandée', ton: 'ok' },
  CONFIRMEE: { libelle: 'Confirmée', ton: 'info' },
  PARTIELLEMENT_RECUE: { libelle: 'Partiellement reçue', ton: 'attention' },
  RECUE: { libelle: 'Reçue', ton: 'ok' },
  ANNULEE: { libelle: 'Annulée', ton: 'neutre' },
  // Dormance
  ACTIVE: { libelle: 'Active', ton: 'ok' },
  ROTATION_LENTE: { libelle: 'Rotation lente', ton: 'neutre' },
  DORMANTE: { libelle: 'Dormante', ton: 'attention' },
  STRATEGIQUE: { libelle: 'Stock stratégique', ton: 'info' },
  // Calcul mensuel
  EN_COURS: { libelle: 'En cours', ton: 'info' },
  REUSSIE: { libelle: 'Réussie', ton: 'ok' },
  ECHOUEE: { libelle: 'Échouée', ton: 'danger' },
  PLANIFIE_AUTO: { libelle: 'Automatique', ton: 'neutre' },
  MANUEL: { libelle: 'Manuel', ton: 'neutre' },
  // Priorité et criticité : 1 est le plus grave
  PRIORITE_1: { libelle: '1 – Urgente', ton: 'danger' },
  PRIORITE_2: { libelle: '2 – Normale', ton: 'info' },
  PRIORITE_3: { libelle: '3 – Basse', ton: 'neutre' },
  CRITICITE_1: { libelle: '1 – Critique', ton: 'danger' },
  CRITICITE_2: { libelle: '2 – Importante', ton: 'info' },
  CRITICITE_3: { libelle: '3 – Secondaire', ton: 'neutre' },
};

export const libelle = (code: string): string => LIBELLES[code]?.libelle ?? code;

/** Liste de choix à partir de codes. */
export const options = (...codes: string[]) =>
  codes.map((valeur) => ({ valeur, libelle: libelle(valeur) }));

export const CRITICITES = [1, 2, 3].map((n) => ({ valeur: n, libelle: libelle(`CRITICITE_${n}`) }));
export const PRIORITES = [1, 2, 3].map((n) => ({ valeur: n, libelle: libelle(`PRIORITE_${n}`) }));
