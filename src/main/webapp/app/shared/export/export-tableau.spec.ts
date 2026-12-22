import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { HttpResponse } from '@angular/common/http';
import { Component, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { provideTranslateService } from '@ngx-translate/core';
import { Observable, of, throwError } from 'rxjs';

import { AlertService } from 'app/core/util';

import { ExportTableau } from './export-tableau';
import { TableauExportService } from './tableau-export.service';

interface Ligne {
  id: number;
}

@Component({
  imports: [ExportTableau],
  template: `
    <jhi-export-tableau titre="Agents" [total]="total()" [lignes]="lignes" [criteres]="criteres" [charger]="charger" />
    <div id="entities">
      <table>
        <thead>
          <tr>
            <th>Numéro</th>
          </tr>
        </thead>
        <tbody>
          @for (ligne of lignes(); track ligne.id) {
            <tr>
              <td>{{ ligne.id }}</td>
            </tr>
          }
        </tbody>
      </table>
    </div>
  `,
})
class Liste {
  readonly total = signal(501);
  readonly lignes = signal<Ligne[]>([{ id: 1 }, { id: 2 }]);
  readonly criteres = { 'nom.contains': ['sou'], sort: ['nom,asc'], page: 3, size: 20 };
  readonly charger = vi.fn((criteres: Record<string, unknown>): Observable<HttpResponse<Ligne[]>> => {
    const debut = Number(criteres['page']) * 500;
    return of(new HttpResponse({ body: Array.from({ length: Math.min(500, 501 - debut) }, (_, i) => ({ id: debut + i + 1 })) }));
  });
}

describe('ExportTableau', () => {
  let fixture: ComponentFixture<Liste>;
  let liste: Liste;
  let exporterExcel: ReturnType<typeof vi.spyOn>;

  const page = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const cliquer = (action: string): void => page().querySelector<HTMLButtonElement>(`[data-cy="${action}"]`)!.click();
  const alertes = (): string[] =>
    TestBed.inject(AlertService)
      .get()
      .map(alerte => alerte.message ?? '');

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideTranslateService()] });
    fixture = TestBed.createComponent(Liste);
    // Le menu lit le tableau dans la page, et `tick()` n'actualise que les vues rattachées à l'application.
    document.body.appendChild(fixture.nativeElement as HTMLElement);
    fixture.autoDetectChanges();
    liste = fixture.componentInstance;
    exporterExcel = vi.spyOn(TestBed.inject(TableauExportService), 'exporterExcel').mockImplementation(() => undefined);
  });

  afterEach(() => {
    page().remove();
    vi.restoreAllMocks();
  });

  it('réunit toutes les pages, avec les critères de la liste et un ordre sans ambiguïté', () => {
    cliquer('exporterToutExcel');

    const appels = liste.charger.mock.calls.map(([criteres]) => criteres);
    expect(appels).toEqual([
      { 'nom.contains': ['sou'], sort: ['nom,asc', 'id,asc'], page: 0, size: 500 },
      { 'nom.contains': ['sou'], sort: ['nom,asc', 'id,asc'], page: 1, size: 500 },
    ]);
    const [lignes, titre] = exporterExcel.mock.calls[0] as [string[][], string];
    expect(titre).toBe('Agents');
    expect(lignes).toHaveLength(502);
    expect(lignes.slice(0, 2)).toEqual([['Numéro'], ['1']]);
    expect(lignes.at(-1)).toEqual(['501']);
  });

  it('rend à la liste les lignes qu’elle affichait', () => {
    cliquer('exporterToutExcel');

    expect(liste.lignes()).toEqual([{ id: 1 }, { id: 2 }]);
    expect(page().querySelectorAll('tbody tr')).toHaveLength(2);
  });

  it('n’exporte que la page affichée quand c’est demandé', () => {
    cliquer('exporterPageExcel');

    expect(liste.charger).not.toHaveBeenCalled();
    expect(exporterExcel).toHaveBeenCalledWith([['Numéro'], ['1'], ['2']], 'Agents');
  });

  it('ne produit rien quand une page manque : un relevé incomplet passerait pour complet', () => {
    const complete = liste.charger.getMockImplementation()!;
    liste.charger.mockImplementation(criteres => (criteres['page'] === 1 ? throwError(() => new Error('panne')) : complete(criteres)));

    cliquer('exporterToutExcel');

    expect(exporterExcel).not.toHaveBeenCalled();
    fixture.detectChanges();
    expect(page().querySelector<HTMLButtonElement>('[data-cy="exporter"]')!.disabled).toBe(false);
  });

  it('demande d’affiner les filtres au-delà de la limite', () => {
    liste.total.set(10_001);
    fixture.detectChanges();

    cliquer('exporterToutExcel');

    expect(liste.charger).not.toHaveBeenCalled();
    expect(alertes()[0]).toContain('Ajoutez un filtre');
  });

  it('prépare la fenêtre du PDF dès le clic, et le dit quand le navigateur la bloque', () => {
    vi.spyOn(TestBed.inject(TableauExportService), 'ouvrirFenetre').mockReturnValue(null);

    cliquer('exporterToutPdf');

    expect(liste.charger).not.toHaveBeenCalled();
    expect(alertes()[0]).toContain('Votre navigateur');
  });
});
