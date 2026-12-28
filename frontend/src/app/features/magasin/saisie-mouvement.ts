import { ApiService } from '../../core/api/api.service';
import { ReferentielService } from '../../core/api/referentiel.service';
import { Champ, DialogueService } from '../../shared/dialogue';
import { libelle, options } from '../../shared/libelles';
import { Piece } from '../../shared/modeles';

const TYPES = options('CORRECTION_INVENTAIRE', 'RETOUR', 'RETOUR_FOURNISSEUR', 'MISE_AU_REBUT');

/** Champs propres à chaque type de mouvement ; le motif est toujours demandé. */
const CHAMPS: Record<string, Champ[]> = {
  CORRECTION_INVENTAIRE: [
    {
      cle: 'quantitePhysiqueComptee',
      libelle: 'Quantité comptée',
      type: 'nombre',
      min: 0,
      aide: 'Elle remplace le stock physique actuel.',
    },
  ],
  RETOUR: [
    {
      cle: 'otId',
      libelle: "Numéro de l'OT",
      type: 'nombre',
      min: 1,
      aide: 'Par exemple 153 pour OT-0153.',
    },
    { cle: 'quantite', libelle: 'Quantité rendue', type: 'nombre', min: 1 },
  ],
  RETOUR_FOURNISSEUR: [{ cle: 'quantite', libelle: 'Quantité', type: 'nombre', min: 1 }],
  MISE_AU_REBUT: [{ cle: 'quantite', libelle: 'Quantité', type: 'nombre', min: 1 }],
};

/** Saisie en deux temps : le type (et la pièce si elle n'est pas donnée), puis les champs de ce type. */
export async function saisirMouvement(
  api: ApiService,
  dialogues: DialogueService,
  referentiel: ReferentielService,
  piece?: Piece,
): Promise<boolean> {
  const choix = await dialogues.demander<{ type: string; pieceId?: number }>({
    titre: piece ? `Mouvement de ${piece.reference}` : 'Nouveau mouvement',
    action: 'Continuer',
    champs: [
      ...(piece
        ? []
        : [
            {
              cle: 'pieceId',
              libelle: 'Pièce',
              type: 'recherche',
              choix: referentiel.choixPieces(),
            } as Champ,
          ]),
      { cle: 'type', libelle: 'Type de mouvement', type: 'choix', choix: TYPES },
    ],
  });
  if (!choix) {
    return false;
  }
  const valeurs = await dialogues.demander({
    titre: libelle(choix.type),
    champs: [...CHAMPS[choix.type], { cle: 'motif', libelle: 'Motif', type: 'zone' }],
  });
  return (
    !!valeurs &&
    api.executer(
      () =>
        api.envoyer('POST', 'mouvements', {
          type: choix.type,
          pieceId: piece?.id ?? choix.pieceId,
          ...valeurs,
        }),
      'Mouvement enregistré.',
    )
  );
}
