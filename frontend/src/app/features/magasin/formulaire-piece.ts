import { Champ, Choix } from '../../shared/dialogue';

export const champsPiece = (fournisseurs: readonly Choix[]): Champ[] => [
  { cle: 'reference', libelle: 'Référence' },
  { cle: 'designation', libelle: 'Désignation' },
  { cle: 'unite', libelle: 'Unité' },
  { cle: 'prixUnitaire', libelle: 'Prix unitaire (DH)', type: 'nombre', min: 0 },
  { cle: 'fournisseurId', libelle: 'Fournisseur principal', type: 'choix', choix: fournisseurs },
  { cle: 'delaiAppro', libelle: "Délai d'approvisionnement (jours)", type: 'nombre', min: 0 },
];
