import { ApiService } from '../../core/api/api.service';
import { ReferentielService } from '../../core/api/referentiel.service';
import { Champ, DialogueService } from '../../shared/dialogue';

interface Proposition {
  disponible: boolean;
  pieces: { pieceId: number; quantiteMontee: number }[];
}

export interface LigneDemande {
  pieceId: number;
  quantite: number;
}

/**
 * Une quantité par pièce de la nomenclature, plus une pièce libre du catalogue ; une quantité vide ou nulle n'est pas
 * demandée. Renvoie undefined si rien n'est choisi.
 */
export async function choisirPieces(
  otId: string,
  api: ApiService,
  dialogues: DialogueService,
  referentiel: ReferentielService,
): Promise<LigneDemande[] | undefined> {
  const proposition = await api.lire<Proposition>(`ot/${otId}/pieces-proposees`);
  const champs: Champ[] = proposition.pieces.map((p) => {
    const disponible = referentiel.fichePiece(p.pieceId)?.quantiteDisponible;
    return {
      cle: `piece-${p.pieceId}`,
      libelle: referentiel.piece(p.pieceId),
      type: 'nombre',
      min: 0,
      facultatif: true,
      aide:
        `Montée : ${p.quantiteMontee}` +
        (disponible === undefined ? '' : ` · disponible : ${disponible}`),
    };
  });
  const valeurs = await dialogues.demander({
    titre: 'Demander des pièces',
    action: 'Demander',
    texte: proposition.disponible
      ? "Pièces de la nomenclature de l'équipement ; laissez à 0 celles qui ne sont pas utiles."
      : 'La nomenclature est momentanément indisponible : choisissez dans le catalogue.',
    champs: [
      ...champs,
      {
        cle: 'autrePiece',
        libelle: 'Autre pièce du catalogue',
        type: 'recherche',
        facultatif: true,
        choix: referentiel.choixPieces(),
      },
      {
        cle: 'autreQuantite',
        libelle: 'Quantité de cette autre pièce',
        type: 'nombre',
        min: 0,
        facultatif: true,
      },
    ],
    valeurs: Object.fromEntries(proposition.pieces.map((p) => [`piece-${p.pieceId}`, 0])),
  });
  const lignes = valeurs ? versLignes(valeurs) : [];
  return lignes.length > 0 ? lignes : undefined;
}

export function versLignes(valeurs: Record<string, unknown>): LigneDemande[] {
  const lignes = Object.entries(valeurs)
    .filter(([cle]) => cle.startsWith('piece-'))
    .map(([cle, quantite]) => ({
      pieceId: Number(cle.slice('piece-'.length)),
      quantite: Number(quantite),
    }));
  if (valeurs['autrePiece']) {
    lignes.push({
      pieceId: Number(valeurs['autrePiece']),
      quantite: Number(valeurs['autreQuantite']),
    });
  }
  return lignes.filter((ligne) => ligne.quantite > 0);
}
