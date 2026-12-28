import { routes } from '../app.routes';
import { Role } from '../core/auth/roles';
import { construireMenu } from './menu';

const ECRANS = routes[0].children ?? [];

const liens = (roles: Role[]) =>
  construireMenu(ECRANS, roles).flatMap((rubrique) =>
    rubrique.entrees.map((entree) => entree.lien),
  );

const ECRANS_DE_TOUS = ['/tableau-de-bord', '/notifications', '/equipements'];

describe('construireMenu', () => {
  it('construireMenu_pourTechnicien_montreSeulementSesEcrans', () => {
    expect(liens(['TECHNICIEN'])).toEqual([
      ...ECRANS_DE_TOUS,
      '/pannes/nouvelle',
      '/mes-ot',
      '/magasin/stock',
    ]);
  });

  it('construireMenu_pourResponsable_montreSeulementSesEcrans', () => {
    expect(liens(['RESP_MAINTENANCE'])).toEqual([
      ...ECRANS_DE_TOUS,
      '/pannes/nouvelle',
      '/ot',
      '/magasin/stock',
      '/achats/demandes',
      '/analyse/temps-arret',
      '/analyse/stock',
      '/analyse/dormantes',
    ]);
  });

  it('construireMenu_pourMagasinier_montreSeulementSesEcrans', () => {
    expect(liens(['MAGASINIER'])).toEqual([
      ...ECRANS_DE_TOUS,
      '/magasin/stock',
      '/magasin/reservations',
      '/magasin/mouvements',
      '/achats/demandes',
      '/achats/commandes',
      '/achats/fournisseurs',
      '/analyse/stock',
      '/analyse/dormantes',
    ]);
  });

  it('construireMenu_pourAdministrateur_montreToutSaufMesOt', () => {
    expect(liens(['ADMIN'])).toEqual([
      ...ECRANS_DE_TOUS,
      '/pannes/nouvelle',
      '/ot',
      '/magasin/stock',
      '/magasin/reservations',
      '/magasin/mouvements',
      '/achats/demandes',
      '/achats/commandes',
      '/achats/fournisseurs',
      '/analyse/temps-arret',
      '/analyse/stock',
      '/analyse/dormantes',
      '/admin/calcul-mensuel',
      '/admin/parametres',
    ]);
  });

  it('construireMenu_sansRoleApplication_montreSeulementEcransOuvertsATous', () => {
    expect(liens([])).toEqual([...ECRANS_DE_TOUS, '/magasin/stock']);
  });

  it('construireMenu_quandRubriqueSansEcranAutorise_rubriqueAbsente', () => {
    const rubriques = construireMenu(ECRANS, ['TECHNICIEN']).map((r) => r.rubrique);
    expect(rubriques).toEqual(['Accueil', 'Équipements', 'Maintenance', 'Magasin']);
  });
});
