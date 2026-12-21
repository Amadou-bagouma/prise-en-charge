import { HttpResponse } from '@angular/common/http';

import { firstValueFrom, of } from 'rxjs';
import { describe, expect, it, vi } from 'vitest';

import { TableauExportService } from './tableau-export.service';

describe('TableauExportService', () => {
  it('loads all matching rows in pages of 500', async () => {
    const service = new TableauExportService();
    const pages: { page: number; size: number }[] = [];

    const rows = await firstValueFrom(
      service.chargerToutesLesLignes(501, (page, size) => {
        pages.push({ page, size });
        return of(new HttpResponse({ body: [{ id: page }] }));
      }),
    );

    expect(pages).toEqual([
      { page: 0, size: 500 },
      { page: 1, size: 500 },
    ]);
    expect(rows).toEqual([{ id: 0 }, { id: 1 }]);
  });

  it('does not request a page when there are no matching rows', async () => {
    const service = new TableauExportService();
    const chargerPage = vi.fn(() => of(new HttpResponse({ body: [] })));

    await expect(firstValueFrom(service.chargerToutesLesLignes(0, chargerPage))).resolves.toEqual([]);

    expect(chargerPage).not.toHaveBeenCalled();
  });

  it('restores the visible rows after exporting all matching rows', () => {
    const service = new TableauExportService();
    let rowsDisplayed = [{ id: 1 }];
    const rowsToExport = [{ id: 2 }];
    const setRows = vi.fn((rows: typeof rowsDisplayed) => (rowsDisplayed = rows));
    const refresh = vi.fn();
    vi.spyOn(service, 'exporterExcel');

    service.exporterAvecToutesLesLignes(
      document.createElement('table'),
      'Agents',
      'excel',
      of(rowsToExport),
      () => rowsDisplayed,
      setRows,
      refresh,
    );

    expect(service.exporterExcel).toHaveBeenCalledOnce();
    expect(rowsDisplayed).toEqual([{ id: 1 }]);
    expect(setRows).toHaveBeenNthCalledWith(1, rowsToExport);
    expect(setRows).toHaveBeenNthCalledWith(2, [{ id: 1 }]);
    expect(refresh).toHaveBeenCalledTimes(2);
  });
});
