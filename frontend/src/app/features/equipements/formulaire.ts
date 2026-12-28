import { Champ } from '../../shared/dialogue';
import { CRITICITES } from '../../shared/libelles';
import { Atelier } from '../../shared/modeles';

export const champsEquipement = (ateliers: readonly Atelier[]): Champ[] => [
  { cle: 'code', libelle: 'Code' },
  { cle: 'designation', libelle: 'Désignation' },
  {
    cle: 'atelierId',
    libelle: 'Atelier',
    type: 'choix',
    choix: ateliers.map((a) => ({ valeur: a.id, libelle: `${a.site} – ${a.nom}` })),
  },
  { cle: 'criticite', libelle: 'Criticité', type: 'choix', choix: CRITICITES },
  { cle: 'fabricant', libelle: 'Fabricant', facultatif: true },
  { cle: 'dateMiseEnService', libelle: 'Date de mise en service', type: 'date', facultatif: true },
];
