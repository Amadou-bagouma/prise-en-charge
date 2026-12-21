import { HttpClient, HttpParams, HttpResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';

import dayjs from 'dayjs/esm';
import { Observable, map } from 'rxjs';

import { serverApiUrl } from 'app/config';
import { IJournalAudit } from '../journal-audit.model';

type RestJournalAudit = Omit<IJournalAudit, 'dateAction'> & { dateAction?: string | null };

@Injectable({ providedIn: 'root' })
export class JournalAuditService {
  private readonly http = inject(HttpClient);
  private readonly resourceUrl = `${serverApiUrl}api/journaux-audit`;

  query(page: number, size: number): Observable<HttpResponse<IJournalAudit[]>> {
    const params = new HttpParams().set('page', page).set('size', size).set('sort', 'dateAction,desc');
    return this.http.get<RestJournalAudit[]>(this.resourceUrl, { params, observe: 'response' }).pipe(
      map(response =>
        response.clone({
          body: (response.body ?? []).map(entry => ({
            ...entry,
            dateAction: entry.dateAction ? dayjs(entry.dateAction) : null,
          })),
        }),
      ),
    );
  }
}
