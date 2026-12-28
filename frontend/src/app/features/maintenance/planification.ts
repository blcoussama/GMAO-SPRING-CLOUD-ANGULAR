import { ApiService } from '../../core/api/api.service';
import { ReferentielService } from '../../core/api/referentiel.service';
import { DialogueService } from '../../shared/dialogue';
import { PRIORITES } from '../../shared/libelles';
import { OtResume } from '../../shared/modeles';

/** Affecte ou réaffecte les techniciens et fixe la priorité ; renvoie vrai si l'OT a changé. */
export async function demanderPlanification(
  ot: OtResume,
  api: ApiService,
  dialogues: DialogueService,
  referentiel: ReferentielService,
): Promise<boolean> {
  const valeurs = await dialogues.demander({
    titre: `Planifier ${ot.numero}`,
    champs: [
      {
        cle: 'technicienIds',
        libelle: 'Techniciens',
        type: 'choix-multiple',
        choix: referentiel.choixTechniciens(),
      },
      { cle: 'priorite', libelle: 'Priorité', type: 'choix', choix: PRIORITES },
    ],
    valeurs: { technicienIds: ot.technicienIds, priorite: ot.priorite },
  });
  return (
    !!valeurs &&
    api.executer(
      () => api.envoyer('PUT', `ot/${ot.id}/planification`, valeurs),
      `${ot.numero} planifié.`,
    )
  );
}
