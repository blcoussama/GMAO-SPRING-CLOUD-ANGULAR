/** Objets échangés avec les API (contrats docs/contrats/openapi). */
export interface Page<T> {
  content: T[];
  page: { size: number; number: number; totalElements: number; totalPages: number };
}

export interface Atelier {
  id: number;
  nom: string;
  site: string;
}

export interface Equipement {
  id: number;
  code: string;
  designation: string;
  atelierId: number;
  atelierNom: string;
  site: string;
  fabricant: string | null;
  dateMiseEnService: string | null;
  criticite: number;
  statut: 'EN_SERVICE' | 'EN_PANNE' | 'ARCHIVE';
}

export interface LigneNomenclature {
  id: number;
  pieceId: number;
  quantiteMontee: number;
}

export interface HistoriquePannes {
  disponible: boolean;
  message: string | null;
  pannes: {
    panneId: number;
    dateDeclaration: string;
    description: string;
    gravite: string;
    avecArret: boolean;
    otId: number;
    otNumero: string;
    otStatut: string;
  }[];
}

export interface OtResume {
  id: number;
  numero: string;
  type: 'CORRECTIF' | 'PREVENTIF';
  equipementId: number;
  panneId: number | null;
  priorite: number;
  statut: string;
  technicienIds: string[];
  dateCreation: string;
  dateCloture: string | null;
}

export interface CompteRendu {
  id: number;
  cause: string;
  actions: string;
  dateSaisie: string;
  statut: 'A_VALIDER' | 'VALIDE' | 'RENVOYE';
  commentaireRenvoi: string | null;
}

export interface OtDetail extends OtResume {
  description: string | null;
  panne: {
    gravite: string;
    avecArret: boolean;
    dateDeclaration: string;
    declarantId: string;
  } | null;
  historique: {
    statut: string;
    dateDebut: string;
    dateFin: string | null;
    utilisateurId: string | null;
    commentaire: string | null;
  }[];
  besoins: {
    id: number;
    pieceId: number;
    quantite: number;
    etatEnvoi: string;
    dateDemande: string;
  }[];
  piecesManquantes: boolean;
  compteRendu: CompteRendu | null;
}

export interface Technicien {
  id: string;
  username: string;
  prenom: string;
  nom: string;
}

export interface Piece {
  id: number;
  reference: string;
  designation: string;
  unite: string;
  prixUnitaire: number;
  fournisseurId: number;
  delaiAppro: number;
  classeAbc: string;
  criticite: number;
  stockMin: number;
  stockMax: number;
  seuilsVerrouilles: boolean;
  etatDormance: string;
  quantitePhysique: number;
  quantiteReservee: number;
  quantiteDisponible: number;
  quantiteEnCommande: number;
  quantiteManquante: number;
  sousSeuilMin: boolean;
  valeurStock: number;
  dateDerniereSortieOt: string | null;
  emplacements: { emplacement: string }[];
}

export interface Reservation {
  id: number;
  otId: number;
  pieceId: number;
  pieceReference: string;
  pieceDesignation: string;
  priorite: number;
  quantiteDemandee: number;
  quantiteReservee: number;
  quantiteManquante: number;
  quantiteSortie: number;
  dateDemande: string;
  statut: string;
}

export interface Mouvement {
  id: number;
  pieceId: number;
  type: string;
  variation: number;
  quantitePhysiqueApres: number;
  otId: number | null;
  commandeId: number | null;
  motif: string | null;
  date: string;
}

export interface Fournisseur {
  id: number;
  raisonSociale: string;
  email: string;
  delaiMoyen: number;
}

export interface DemandeAchat {
  id: number;
  pieceId: number;
  fournisseurId: number;
  otId: number | null;
  quantite: number;
  prixUnitaire: number;
  urgente: boolean;
  origine: string;
  statut: string;
  motifRejet: string | null;
  dateCreation: string;
  commandeId: number | null;
}

export interface Commande {
  id: number;
  numero: string;
  fournisseurId: number;
  statut: string;
  dateCommande: string;
  dateLivraisonPrevue: string | null;
  enRetard: boolean;
  motifAnnulation: string | null;
  lignes: { pieceId: number; quantite: number; quantiteRecue: number; prixUnitaire: number }[];
}

export interface MesuresArret {
  nbPannesAvecArret: number;
  priseEnChargeMinutes: number;
  diagnosticMinutes: number;
  attentePieceMinutes: number;
  reparationMinutes: number;
  totalMinutes: number;
  partAttentePiece: number | null;
  mttrMinutes: number | null;
  mtbfMinutes: number | null;
}

export interface TempsArret {
  global: MesuresArret;
  groupes: (MesuresArret & { cle: string; libelle: string })[];
  ots: {
    otId: number;
    equipementId: number;
    date: string;
    totalMinutes: number;
    attentePieceMinutes: number;
    termine: boolean;
  }[];
}

export interface IndicateursStock {
  valeurStock: number;
  valeurImmobilisee: number;
  nbDemandes: number;
  nbRuptures: number;
  tauxServiceReel: number | null;
  repartitionAbc: { classeAbc: string; nbPieces: number; valeurStock: number }[];
  matrice: { criticite: number; classeAbc: string; nbPieces: number; valeurStock: number }[];
  parMois: {
    mois: string;
    valeurStock: number;
    nbDemandes: number;
    nbRuptures: number;
    tauxServiceReel: number | null;
    quantiteConsommee: number;
  }[];
  donneesAJour: boolean;
}

export interface Execution {
  id: number;
  declenchement: string;
  periode: string;
  statut: string;
  dateDebut: string;
  dureeSecondes: number | null;
  messageErreur: string | null;
  nouvellesPiecesDormantes: number | null;
  jobs: { nom: string; statut: string; lus: number; ecrits: number; ignores: number }[];
}

export interface Parametre {
  cle: string;
  valeur: string;
  type: 'ENTIER' | 'DECIMAL' | 'CRON';
  description: string;
}

export interface Notification {
  id: number;
  type: string;
  message: string;
  urgente: boolean;
  dateEnvoi: string;
  lu: boolean;
}
