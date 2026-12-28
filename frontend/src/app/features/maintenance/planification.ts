import { ApiService } from '../../core/api/api.service';
import { ReferentielService } from '../../core/api/referentiel.service';
import { DialogueService } from '../../shared/dialogue';
import { PRIORITES } from '../../shared/libelles';
import { OtDetail, OtResume } from '../../shared/modeles';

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

/** Crée une intervention sans panne, déjà planifiée ; renvoie l'OT, ou undefined si rien n'est créé. */
export async function demanderPreventif(
  api: ApiService,
  dialogues: DialogueService,
  referentiel: ReferentielService,
): Promise<OtDetail | undefined> {
  const valeurs = await dialogues.demander({
    titre: 'Nouvel OT préventif',
    action: 'Créer',
    texte: "Une intervention prévue à l'avance, sans panne : contrôle, graissage, pièce à changer…",
    champs: [
      {
        cle: 'equipementId',
        libelle: 'Équipement',
        type: 'recherche',
        choix: referentiel.choixEquipements(),
      },
      { cle: 'description', libelle: 'Travail à faire', type: 'zone', max: 2000 },
      {
        cle: 'technicienIds',
        libelle: 'Techniciens',
        type: 'choix-multiple',
        choix: referentiel.choixTechniciens(),
      },
      { cle: 'priorite', libelle: 'Priorité', type: 'choix', choix: PRIORITES },
    ],
    valeurs: { priorite: 2 },
  });
  let ot: OtDetail | undefined;
  if (valeurs) {
    await api.executer(async () => {
      ot = await api.envoyer<OtDetail>('POST', 'ot', valeurs);
    }, 'OT préventif créé.');
  }
  return ot;
}
