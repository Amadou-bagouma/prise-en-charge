import { describe, expect, it } from 'vitest';
import { FormControl } from '@angular/forms';

import { preremplirNomEnfant } from './nom-enfant';

describe('preremplirNomEnfant', () => {
  it('met le nom et le prenom de l agent pour un enfant quand le nom est vide', () => {
    const nom = new FormControl<string | null | undefined>(null);

    const prerempli = preremplirNomEnfant(nom, 'ENFANT', { nom: 'ISSA', prenom: 'ALI' }, null);

    expect(nom.value).toBe('ISSA ALI');
    expect(prerempli).toBe('ISSA ALI');
  });

  it('ne remplace pas un nom saisi a la main', () => {
    const nom = new FormControl<string | null | undefined>('MOUSSA');

    const prerempli = preremplirNomEnfant(nom, 'ENFANT', { nom: 'ISSA', prenom: 'ALI' }, null);

    expect(nom.value).toBe('MOUSSA');
    expect(prerempli).toBeNull();
  });

  it('retire le nom pose automatiquement quand on quitte Enfant', () => {
    const nom = new FormControl<string | null | undefined>('ISSA ALI');

    const prerempli = preremplirNomEnfant(nom, 'CONJOINT', { nom: 'ISSA', prenom: 'ALI' }, 'ISSA ALI');

    expect(nom.value).toBeNull();
    expect(prerempli).toBeNull();
  });

  it('suit le changement d agent tant que le nom n a pas ete modifie', () => {
    const nom = new FormControl<string | null | undefined>('ISSA ALI');

    const prerempli = preremplirNomEnfant(nom, 'ENFANT', { nom: 'GARBA', prenom: 'MOUSSA' }, 'ISSA ALI');

    expect(nom.value).toBe('GARBA MOUSSA');
    expect(prerempli).toBe('GARBA MOUSSA');
  });

  it('ne touche a rien pour un conjoint', () => {
    const nom = new FormControl<string | null | undefined>(null);

    const prerempli = preremplirNomEnfant(nom, 'CONJOINT', { nom: 'ISSA', prenom: 'ALI' }, null);

    expect(nom.value).toBeNull();
    expect(prerempli).toBeNull();
  });

  it('ignore les espaces en trop du nom de l agent', () => {
    const nom = new FormControl<string | null | undefined>(null);

    const prerempli = preremplirNomEnfant(nom, 'ENFANT', { nom: 'abdou ', prenom: ' soumaila  ' }, null);
    expect(nom.value).toBe('abdou soumaila');

    preremplirNomEnfant(nom, 'CONJOINT', { nom: 'abdou ', prenom: ' soumaila  ' }, prerempli);
    expect(nom.value).toBeNull();
  });
});
