import { versLignes } from './demande-pieces';

describe('versLignes', () => {
  it('neGardeQueLesQuantitesDemandees_etAjouteLaPieceLibre', () => {
    expect(
      versLignes({
        'piece-12': 2,
        'piece-15': 0,
        'piece-18': null,
        autrePiece: 40,
        autreQuantite: 1,
      }),
    ).toEqual([
      { pieceId: 12, quantite: 2 },
      { pieceId: 40, quantite: 1 },
    ]);
    expect(versLignes({ 'piece-12': 0, autrePiece: 40, autreQuantite: null })).toEqual([]);
  });
});
