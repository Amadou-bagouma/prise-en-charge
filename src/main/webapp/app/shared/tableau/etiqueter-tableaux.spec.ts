import { describe, expect, it } from 'vitest';

import { etiqueterTableaux } from './etiqueter-tableaux';

describe('etiqueterTableaux', () => {
  it('reporte l’intitulé des colonnes sur les cellules, sauf pour les actions et les lignes vides', () => {
    const page = document.createElement('div');
    page.innerHTML = `<table class="pec-tbl">
      <thead><tr><th><div><span> Nom </span></div></th><th><span class="visually-hidden">Actions</span></th></tr></thead>
      <tbody><tr><td>SOULEY</td><td>Voir</td></tr><tr><td colspan="2">Aucun agent</td></tr></tbody></table>`;

    etiqueterTableaux(page);

    expect(Array.from(page.querySelectorAll('td')).map(td => td.dataset['lib'])).toEqual(['Nom', '', undefined]);
  });
});
