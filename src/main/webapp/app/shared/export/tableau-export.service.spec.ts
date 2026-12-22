import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { TableauExportService } from './tableau-export.service';

describe('TableauExportService', () => {
  const service = new TableauExportService();
  let fichiers: Blob[];
  let nomFichier: string;

  beforeEach(() => {
    // D'autres specs laissent une horloge simulée : la lecture d'un fichier n'y finirait jamais.
    vi.useRealTimers();
    fichiers = [];
    nomFichier = '';
    vi.stubGlobal(
      'URL',
      Object.assign(URL, {
        createObjectURL(blob: Blob) {
          fichiers.push(blob);
          return 'blob:test';
        },
        revokeObjectURL: vi.fn(),
      }),
    );
    vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(function (this: HTMLAnchorElement) {
      nomFichier = this.download;
    });
  });

  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  const lignes = (html: string): string[][] => {
    const table = document.createElement('table');
    table.innerHTML = html;
    return service.lireTableau(table);
  };

  /** Un `Blob` ne se lit pas partout avec `text()` : `FileReader`, si. */
  const lire = async (blob: Blob): Promise<string> =>
    new Promise(resolve => {
      const lecteur = new FileReader();
      lecteur.onload = () => resolve(lecteur.result as string);
      lecteur.readAsText(blob);
    });

  it('exporte les lignes affichées, sans la colonne des actions', async () => {
    service.exporterExcel(
      lignes(`
        <thead><tr><th>Matricule</th><th>Nom</th><th>Actions</th></tr></thead>
        <tbody><tr><td>3060</td><td> SOULEY </td><td>Ouvrir</td></tr></tbody>`),
      'Liste des agents',
    );

    expect(nomFichier).toBe('liste-des-agents.csv');
    expect((await lire(fichiers[0])).replace('\uFEFF', '')).toBe('"Matricule";"Nom"\r\n"3060";"SOULEY"');
  });

  it('neutralise une cellule que le tableur prendrait pour une formule, et double les guillemets', async () => {
    service.exporterExcel(lignes('<tr><th>Nom</th></tr><tr><td>=1+1</td></tr><tr><td>dit "Awa"</td></tr>'), 'Agents');

    const contenu = await lire(fichiers[0]);
    expect(contenu).toContain('"\'=1+1"');
    expect(contenu).toContain('dit ""Awa""');
  });

  it("ne produit rien quand il n'y a aucune ligne à exporter", () => {
    service.exporterExcel(lignes('<tr><th>Nom</th></tr>'), 'Agents');
    service.exporterExcel(service.lireTableau(null), 'Agents');

    expect(fichiers).toHaveLength(0);
  });

  it('sépare les éléments superposés, préfère la valeur destinée à l’export et écarte la ligne « aucun résultat »', () => {
    expect(
      lignes(`
        <tr><th>Assuré</th><th>Dépôt</th></tr>
        <tr><td><span>SOULEY Hadiza</span><span>Agent · <b>3060</b></span></td><td data-export="20/12/2026">20/12/2026<i>il y a 2 j</i></td></tr>
        <tr><td colspan="2">Aucun résultat</td></tr>`),
    ).toEqual([
      ['Assuré', 'Dépôt'],
      ['SOULEY Hadiza Agent · 3060', '20/12/2026'],
    ]);
  });

  it('garde la colonne « Action » de l’historique, et n’écarte que la dernière', () => {
    expect(lignes('<tr><th>Action</th><th>Par</th><th>Actions</th></tr><tr><td>Soumission</td><td>awa</td><td>Voir</td></tr>')).toEqual([
      ['Action', 'Par'],
      ['Soumission', 'awa'],
    ]);
  });
});
