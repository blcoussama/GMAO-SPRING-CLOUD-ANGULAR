import { parametres } from './api.service';

describe('parametres', () => {
  it('filtresVides_neSontPasEnvoyes_etLesListesSontRepetees', () => {
    const resultat = parametres({
      recherche: '',
      criticite: null,
      page: 0,
      urgente: false,
      statut: ['CREEE', 'VALIDEE'],
    });
    expect(resultat.toString()).toBe('page=0&urgente=false&statut=CREEE&statut=VALIDEE');
  });
});
