import { beforeAll, beforeEach, describe, expect, it, vi } from 'vitest';

import { activerRechercheDansLesSelecteurs } from './select-search';

describe('sélecteur avec recherche', () => {
  let champ: HTMLInputElement;
  const choix = (): (string | null)[] => Array.from(document.querySelectorAll('[role="option"]')).map(o => o.textContent);

  beforeAll(() => {
    Element.prototype.scrollIntoView = vi.fn();
    activerRechercheDansLesSelecteurs();
  });

  beforeEach(async () => {
    document.body.innerHTML =
      '<label for="c">Cause</label><select id="c"><option>Décès</option><option selected>Démission</option><option>Retraite</option></select>';
    await vi.waitFor(() => expect(document.getElementById('c-recherche')).not.toBeNull());
    champ = document.getElementById('c-recherche') as HTMLInputElement;
  });

  it('propose tous les choix à l’ouverture, même quand une valeur est déjà choisie', () => {
    champ.dispatchEvent(new Event('focus'));

    expect(champ.value).toBe('Démission');
    expect(choix()).toEqual(['Décès', 'Démission', 'Retraite']);
  });

  it('filtre dès que l’on tape, sans tenir compte des accents', () => {
    champ.dispatchEvent(new Event('focus'));
    champ.value = 'dece';
    champ.dispatchEvent(new Event('input'));

    expect(choix()).toEqual(['Décès']);
  });

  it('referme la liste avec Échap sans fermer la fenêtre qui la contient', () => {
    const fenetre = vi.fn();
    document.body.addEventListener('keydown', fenetre);
    champ.dispatchEvent(new Event('focus'));
    champ.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }));

    expect(document.querySelector<HTMLElement>('[role="listbox"]')?.hidden).toBe(true);
    expect(fenetre).not.toHaveBeenCalled();
    document.body.removeEventListener('keydown', fenetre);
  });
});
