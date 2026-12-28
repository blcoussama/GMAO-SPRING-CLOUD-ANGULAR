import { moisAvant } from './periodes';

describe('moisAvant', () => {
  it('changeDAnneeQuandIlLeFaut', () => {
    expect(moisAvant('2026-12', 11)).toBe('2026-01');
    expect(moisAvant('2026-02', 3)).toBe('2025-11');
    expect(moisAvant('2026-01', 1)).toBe('2025-12');
  });
});
