import { DateMarocPipe, DirhamsPipe, MoisPipe, TauxPipe, formaterDuree } from './pipes';

describe('affichage des valeurs', () => {
  it('duree_choisitLUniteLaPlusLisible', () => {
    expect([null, 0, 45, 60, 100, 1440, 3120].map(formaterDuree)).toEqual([
      '—',
      '0 min',
      '45 min',
      '1 h',
      '1 h 40 min',
      '1 j',
      '2 j 4 h',
    ]);
  });

  it('date_estAfficheeALHeureDuMaroc', () => {
    // GMT+1 en juin 2026
    expect(new DateMarocPipe().transform('2026-06-10T23:30:00Z')).toBe('11/06/2026 00:30');
    expect(new DateMarocPipe().transform('2026-12-16', 'jour')).toBe('16/12/2026');
    expect(new DateMarocPipe().transform(null)).toBe('—');
  });

  it('mois_estEcritEnToutesLettres', () => {
    expect(new MoisPipe().transform('2026-11')).toBe('novembre 2026');
  });

  it('montantEtTaux_sontEnFrancais', () => {
    expect(new DirhamsPipe().transform(7500.5).replace(/\s/g, ' ')).toBe('7 500,50 DH');
    expect(new DirhamsPipe().transform(80)).toBe('80\u00a0DH');
    expect(new TauxPipe().transform(0.944).replace(/\s/g, ' ')).toBe('94,4 %');
    expect(new TauxPipe().transform(null)).toBe('—');
  });
});
