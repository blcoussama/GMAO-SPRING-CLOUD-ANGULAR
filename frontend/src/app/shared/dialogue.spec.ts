import { TestBed } from '@angular/core/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { DialogueFormulaire, Formulaire } from './dialogue';

describe('DialogueFormulaire', () => {
  const close = vi.fn();

  async function ouvrir(donnees: Formulaire) {
    close.mockReset();
    TestBed.configureTestingModule({
      imports: [DialogueFormulaire],
      providers: [
        { provide: MAT_DIALOG_DATA, useValue: donnees },
        { provide: MatDialogRef, useValue: { close } },
      ],
    });
    const fixture = TestBed.createComponent(DialogueFormulaire);
    await fixture.whenStable();
    const envoyer = async () => {
      fixture.nativeElement.querySelector('form').dispatchEvent(new Event('submit'));
      await fixture.whenStable();
    };
    return { element: fixture.nativeElement as HTMLElement, envoyer };
  }

  it('champObligatoireVide_neFermePasLaBoite', async () => {
    const { envoyer } = await ouvrir({
      titre: 'Motif',
      champs: [{ cle: 'motif', libelle: 'Motif', type: 'zone' }],
    });
    await envoyer();
    expect(close).not.toHaveBeenCalled();
  });

  it('valeursValides_sontRenvoyees', async () => {
    const { envoyer } = await ouvrir({
      titre: 'Pièce',
      champs: [
        {
          cle: 'pieceId',
          libelle: 'Pièce',
          type: 'recherche',
          choix: [{ valeur: 7, libelle: 'ROUL — Roulement' }],
        },
        { cle: 'note', libelle: 'Note', facultatif: true },
      ],
      valeurs: { pieceId: 7 },
    });
    await envoyer();
    expect(close).toHaveBeenCalledWith({ pieceId: 7 });
  });

  it('texteTapeSansChoisir_estRefuse', async () => {
    const { envoyer } = await ouvrir({
      titre: 'Pièce',
      champs: [
        {
          cle: 'pieceId',
          libelle: 'Pièce',
          type: 'recherche',
          choix: [{ valeur: 7, libelle: 'ROUL' }],
        },
      ],
      valeurs: { pieceId: 'rou' },
    });
    await envoyer();
    expect(close).not.toHaveBeenCalled();
  });
});
