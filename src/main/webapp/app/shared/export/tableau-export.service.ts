import { Injectable } from '@angular/core';

type LigneTableau = string[];

/** Exports a displayed list without a third-party service or an Internet connection. */
@Injectable({ providedIn: 'root' })
export class TableauExportService {
  exporterExcel(table: HTMLTableElement | null, nom: string): void {
    const tableau = this.lireTableau(table);
    if (!tableau || tableau.length < 2) return;

    const csv = tableau
      .map(ligne =>
        ligne
          .map(cellule => {
            const contenu = /^[=+\-@\t\r]/.test(cellule) ? `'${cellule}` : cellule;
            return `"${contenu.replaceAll('"', '""')}"`;
          })
          .join(';'),
      )
      .join('\r\n');
    this.telecharger(new Blob(['\uFEFF', csv], { type: 'text/csv;charset=utf-8' }), `${this.nomFichier(nom)}.csv`);
  }

  imprimerPdf(table: HTMLTableElement | null, nom: string): void {
    const tableau = this.lireTableau(table);
    if (!tableau || tableau.length < 2) return;

    const fenetre = window.open('', '_blank');
    if (!fenetre) return;
    const [entetes, ...lignes] = tableau;
    const cellules = (ligne: LigneTableau, balise: 'th' | 'td'): string =>
      ligne.map(cellule => `<${balise}>${this.echapperHtml(cellule)}</${balise}>`).join('');
    const dateEdition = new Intl.DateTimeFormat('fr-FR', {
      dateStyle: 'long',
      timeStyle: 'short',
      timeZone: 'Africa/Niamey',
    }).format(new Date());
    const logo = this.echapperHtml(new URL('/content/images/logo-cnss.png', document.baseURI).href);
    fenetre.document
      .write(`<!doctype html><html lang="fr"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>${this.echapperHtml(nom)}</title>
      <style>
        :root{font-family:Arial,Helvetica,sans-serif;color:#16263a;font-size:10pt}*{box-sizing:border-box}body{margin:0;background:#eef2f6;padding:24px}.document{max-width:1200px;margin:0 auto;background:#fff;padding:34px 40px;box-shadow:0 8px 32px #10243a1c}.entete{display:flex;align-items:center;gap:18px;padding-bottom:20px;border-bottom:3px solid #0876a8}.logo{width:78px;height:78px;object-fit:contain;flex:0 0 auto}.identite{flex:1}.republique{font-size:9pt;text-transform:uppercase;letter-spacing:.12em;color:#54677b;margin:0 0 5px}.institution{font-size:16pt;font-weight:700;letter-spacing:.02em;margin:0;color:#12334b}.service{font-size:9.5pt;color:#52687b;margin:5px 0 0}.sceau{font-size:8pt;line-height:1.5;text-align:right;color:#52687b;border-left:1px solid #dbe3ea;padding-left:18px}.document-titre{padding:23px 0 17px}.document-titre h1{font-size:19pt;line-height:1.2;margin:0 0 12px;color:#12334b}.metadonnees{display:flex;flex-wrap:wrap;gap:8px 26px;color:#53677a;font-size:9pt}.metadonnees strong{color:#263c50}.tableau-resume{margin:0 0 12px;padding:9px 12px;background:#f0f6fa;border-left:3px solid #0876a8;color:#344c60;font-size:9pt}.tableau-resume strong{color:#12334b}table{border-collapse:collapse;width:100%;table-layout:auto;font-size:8.5pt}thead{display:table-header-group}th,td{border:1px solid #ccd6df;padding:8px 9px;text-align:left;vertical-align:top;overflow-wrap:anywhere}th{background:#e8f0f5;color:#173b55;font-size:8pt;font-weight:700}tbody tr:nth-child(even){background:#f7f9fb}tr{break-inside:avoid}.pied{display:flex;justify-content:space-between;gap:16px;border-top:1px solid #dbe3ea;margin-top:24px;padding-top:10px;color:#697b8b;font-size:8pt}.pied span:last-child{text-align:right}@page{size:landscape;margin:14mm}@media print{body{padding:0;background:#fff}.document{max-width:none;padding:0;box-shadow:none}.entete{padding-bottom:13px}.document-titre{padding:17px 0 12px}.pied{margin-top:16px;-webkit-print-color-adjust:exact;print-color-adjust:exact}th,.tableau-resume,tbody tr:nth-child(even){-webkit-print-color-adjust:exact;print-color-adjust:exact}a{color:inherit;text-decoration:none}}
      </style></head><body><main class="document">
      <header class="entete"><img class="logo" src="${logo}" alt="Logo de la CNSS du Niger"><div class="identite"><p class="republique">République du Niger · Fraternité · Travail · Progrès</p><p class="institution">Caisse Nationale de Sécurité Sociale</p><p class="service">Gestion de la prise en charge médicale · PECCNSS</p></div><div class="sceau">DOCUMENT DE TRAVAIL<br>ÉDITION INFORMATIQUE</div></header>
      <section class="document-titre"><h1>${this.echapperHtml(nom.replace(/\s*[—-]\s*page affichée\s*$/i, ''))}</h1><div class="metadonnees"><span><strong>Date d’édition :</strong> ${this.echapperHtml(dateEdition)}</span><span><strong>Nombre de lignes :</strong> ${lignes.length}</span><span><strong>Périmètre :</strong> page affichée et filtres actifs</span></div></section>
      <p class="tableau-resume">Ce relevé présente les résultats visibles dans l’application au moment de l’édition.</p>
      <table><thead><tr>${cellules(entetes, 'th')}</tr></thead><tbody>${lignes.map(ligne => `<tr>${cellules(ligne, 'td')}</tr>`).join('')}</tbody></table>
      <footer class="pied"><span>PECCNSS · Caisse Nationale de Sécurité Sociale du Niger</span><span>Document généré le ${this.echapperHtml(dateEdition)} · Données confidentielles réservées aux personnes habilitées</span></footer>
      </main><script>window.addEventListener('load',()=>window.print())</script></body></html>`);
    fenetre.document.close();
  }

  private lireTableau(table: HTMLTableElement | null): LigneTableau[] | null {
    if (!table) return null;
    const lignes = [...table.querySelectorAll('tr')].map(tr =>
      [...tr.querySelectorAll('th,td')].map(cellule => (cellule.textContent ?? '').trim()),
    );
    if (!lignes.length) return null;
    const entetes = lignes[0];
    const indexActions = entetes.findIndex((entete, index) => /^actions?$/i.test(entete) || (index === entetes.length - 1 && !entete));
    return lignes.map(ligne => (indexActions < 0 ? ligne : ligne.filter((_, index) => index !== indexActions)));
  }

  private telecharger(blob: Blob, nom: string): void {
    const url = URL.createObjectURL(blob);
    const lien = document.createElement('a');
    lien.href = url;
    lien.download = nom;
    lien.click();
    window.setTimeout(() => URL.revokeObjectURL(url), 1_000);
  }

  private nomFichier(nom: string): string {
    return nom
      .normalize('NFD')
      .replace(/[\u0300-\u036f]/g, '')
      .toLowerCase()
      .replace(/[^a-z0-9]+/g, '-')
      .replace(/^-|-$/g, '');
  }

  private echapperHtml(texte: string): string {
    return texte
      .replaceAll('&', '&amp;')
      .replaceAll('<', '&lt;')
      .replaceAll('>', '&gt;')
      .replaceAll('"', '&quot;')
      .replaceAll("'", '&#39;');
  }
}
