import { describe, expect, it } from 'vitest';

import { libelleAction } from './libelle-action';

describe('libelleAction', () => {
  it.each([
    ['VALIDATION_DRH', 'Validée par la DRH'],
    ['GESTE_INCONNU', 'Geste inconnu'],
    ['Déjà rédigé', 'Déjà rédigé'],
    [null, '—'],
  ])('%s se lit « %s »', (code, attendu) => {
    expect(libelleAction(code)).toBe(attendu);
  });
});
