import { Routes } from '@angular/router';
import { ecran } from '../../core/navigation/ecran';

export const MAINTENANCE_ROUTES: Routes = [
  ecran(
    'pannes/nouvelle',
    {
      titre: 'Signaler une panne',
      roles: ['TECHNICIEN', 'RESP_MAINTENANCE', 'ADMIN'],
      menu: { rubrique: 'Maintenance', icone: 'report_problem' },
    },
    () => import('./signaler-panne').then((m) => m.SignalerPanne),
  ),
  ecran(
    'ot',
    {
      titre: 'Tableau des OT',
      roles: ['RESP_MAINTENANCE', 'ADMIN'],
      menu: { rubrique: 'Maintenance', icone: 'view_kanban' },
    },
    () => import('./tableau-ot').then((m) => m.TableauOt),
  ),
  ecran(
    'mes-ot',
    {
      titre: 'Mes OT',
      roles: ['TECHNICIEN'],
      menu: { rubrique: 'Maintenance', icone: 'assignment_ind' },
    },
    () => import('./mes-ot').then((m) => m.MesOt),
  ),
  ecran('ot/:id', { titre: "Détail d'un OT" }, () => import('./detail-ot').then((m) => m.DetailOt)), // droits vérifiés par le service (ses OT pour un technicien)
];
