import { Routes } from '@angular/router';
import { ecran } from '../../core/navigation/ecran';

export const MAINTENANCE_ROUTES: Routes = [
  ecran('pannes/nouvelle', {
    titre: 'Signaler une panne',
    roles: ['TECHNICIEN', 'RESP_MAINTENANCE', 'ADMIN'],
    menu: { rubrique: 'Maintenance', icone: 'report_problem' },
  }),
  ecran('ot', {
    titre: 'Tableau des OT',
    roles: ['RESP_MAINTENANCE', 'ADMIN'],
    menu: { rubrique: 'Maintenance', icone: 'view_kanban' },
  }),
  ecran('mes-ot', {
    titre: 'Mes OT',
    roles: ['TECHNICIEN'],
    menu: { rubrique: 'Maintenance', icone: 'assignment_ind' },
  }),
  ecran('ot/:id', { titre: "Détail d'un OT" }), // droits vérifiés par le service (ses OT pour un technicien)
];
