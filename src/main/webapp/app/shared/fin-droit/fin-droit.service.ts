import { HttpClient, HttpParams, HttpResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';

import dayjs from 'dayjs/esm';
import { Observable, map } from 'rxjs';

import { serverApiUrl } from 'app/config';

import { EtatFinDroit, IFinDroit } from './fin-droit.model';

type RestFinDroit = Omit<IFinDroit, 'dateEffet' | 'creeLe' | 'appliqueLe' | 'clotureLe'> & {
  dateEffet: string | null;
  creeLe?: string | null;
  appliqueLe?: string | null;
  clotureLe?: string | null;
};

export interface DecisionFinDroit {
  type: string;
  dateEffet: string;
  reference?: string | null;
  observation?: string | null;
}

@Injectable({ providedIn: 'root' })
export class FinDroitService {
  private readonly http = inject(HttpClient);
  private readonly api = `${serverApiUrl}api`;

  deciderPourAgent(agentId: number, decision: DecisionFinDroit): Observable<IFinDroit> {
    return this.http.post<RestFinDroit>(`${this.api}/agents/${agentId}/fins-droit`, decision).pipe(map(r => this.convertir(r)));
  }

  deciderPourAyantDroit(ayantDroitId: number, decision: DecisionFinDroit): Observable<IFinDroit> {
    return this.http.post<RestFinDroit>(`${this.api}/ayant-droits/${ayantDroitId}/fins-droit`, decision).pipe(map(r => this.convertir(r)));
  }

  reintegrerAgent(agentId: number, motif: string): Observable<unknown> {
    return this.http.post(`${this.api}/agents/${agentId}/reintegration`, { motif });
  }

  reintegrerAyantDroit(ayantDroitId: number, motif: string): Observable<unknown> {
    return this.http.post(`${this.api}/ayant-droits/${ayantDroitId}/reintegration`, { motif });
  }

  annuler(id: number, motif: string): Observable<IFinDroit> {
    return this.http.post<RestFinDroit>(`${this.api}/fins-droit/${id}/annulation`, { motif }).pipe(map(r => this.convertir(r)));
  }

  historiqueAgent(agentId: number): Observable<IFinDroit[]> {
    return this.http.get<RestFinDroit[]>(`${this.api}/agents/${agentId}/fins-droit`).pipe(map(l => l.map(r => this.convertir(r))));
  }

  historiqueAyantDroit(ayantDroitId: number): Observable<IFinDroit[]> {
    return this.http
      .get<RestFinDroit[]>(`${this.api}/ayant-droits/${ayantDroitId}/fins-droit`)
      .pipe(map(l => l.map(r => this.convertir(r))));
  }

  /** L'âge auquel un enfant cesse d'être couvert, tel que réglé dans les paramètres. */
  ageLimite(): Observable<number> {
    return this.http.get<number>(`${this.api}/fins-droit/age-limite`);
  }

  aVenir(jours?: number): Observable<IFinDroit[]> {
    const params = jours ? new HttpParams().set('jours', jours) : undefined;
    return this.http.get<RestFinDroit[]>(`${this.api}/fins-droit/a-venir`, { params }).pipe(map(l => l.map(r => this.convertir(r))));
  }

  lister(etat: EtatFinDroit | null, page: number, size: number): Observable<HttpResponse<IFinDroit[]>> {
    let params = new HttpParams().set('page', page).set('size', size).append('sort', 'dateEffet,desc').append('sort', 'id,desc');
    if (etat) {
      params = params.set('etat', etat);
    }
    return this.http
      .get<RestFinDroit[]>(`${this.api}/fins-droit`, { params, observe: 'response' })
      .pipe(map(res => res.clone({ body: (res.body ?? []).map(r => this.convertir(r)) })));
  }

  private convertir(r: RestFinDroit): IFinDroit {
    return {
      ...r,
      dateEffet: r.dateEffet ? dayjs(r.dateEffet) : null,
      creeLe: r.creeLe ? dayjs(r.creeLe) : null,
      appliqueLe: r.appliqueLe ? dayjs(r.appliqueLe) : null,
      clotureLe: r.clotureLe ? dayjs(r.clotureLe) : null,
    };
  }
}
