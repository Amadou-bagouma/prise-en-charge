import { HttpClient } from '@angular/common/http';
import { Service, inject } from '@angular/core';

import { Observable, catchError, forkJoin, map, of } from 'rxjs';

import { serverApiUrl } from 'app/config';
import { AccountService } from 'app/core/auth';
import { createRequestOption } from 'app/core/request';
import { voitBeneficiaires } from 'app/shared/auth';
import { Action } from 'app/shared/jhipster/actions.constants';
import { Authority } from 'app/shared/jhipster/constants';

/** Ce qui dépend d'un élément du référentiel : de quoi le compter, et où le lire. */
export interface Lien {
  singulier: string;
  pluriel: string;
  icone: 'users' | 'building' | 'hospital' | 'file-medical';
  ressource: string;
  critere: string;
  id: number;
  /** L'écran de la liste, ou rien pour qui n'y a pas accès : le nombre se lit alors sans mener nulle part. */
  route: string | null;
}

/** Un lien et son effectif ; `null` quand le serveur n'a pas pu répondre. */
export interface Rattachement extends Lien {
  nombre: number | null;
}

export type NatureReferentiel = 'region' | 'direction' | 'gestion' | 'fonction' | 'etablissement';

@Service()
export class RattachementsService {
  private readonly http = inject(HttpClient);
  private readonly accountService = inject(AccountService);

  /**
   * Les liens d'un élément, réduits à ceux que le compte peut compter sans se tromper.
   *
   * Hors administration, le serveur borne agents, établissements et demandes à la région du compte :
   * interrogé sur une autre région, il répondrait par les chiffres de la sienne. Mieux vaut alors ne
   * rien annoncer.
   */
  liens(nature: NatureReferentiel, id: number, regionId?: number | null): Lien[] {
    const maRegion = this.regionImposee();
    const horsDeMaRegion = maRegion !== null && regionId !== maRegion;
    const portee = maRegion === null ? '' : ' de votre région';
    const agents = (critere: string, suffixe: string): Lien[] =>
      this.a(Action.AGENT_CONSULTER)
        ? [
            {
              singulier: `agent${suffixe}`,
              pluriel: `agents${suffixe}`,
              icone: 'users',
              ressource: 'api/agents',
              critere,
              id,
              route: voitBeneficiaires(this.accountService) ? '/agent' : null,
            },
          ]
        : [];

    switch (nature) {
      case 'region':
        return [
          {
            singulier: 'direction',
            pluriel: 'directions',
            icone: 'building',
            ressource: 'api/directions',
            critere: 'regionId',
            id,
            route: '/direction',
          },
          ...(horsDeMaRegion
            ? []
            : [
                {
                  singulier: 'établissement de santé',
                  pluriel: 'établissements de santé',
                  icone: 'hospital' as const,
                  ressource: 'api/etablissement-santes',
                  critere: 'regionId',
                  id,
                  route: '/etablissement-sante',
                },
                ...agents('regionId', ''),
              ]),
        ];
      case 'direction':
        return horsDeMaRegion ? [] : agents('directionId', '');
      case 'gestion':
        return agents('gestionId', portee);
      case 'fonction':
        return agents('fonctionId', portee);
      case 'etablissement':
        return this.a(Action.DEMANDE_CONSULTER)
          ? [
              {
                singulier: `demande de prise en charge${portee}`,
                pluriel: `demandes de prise en charge${portee}`,
                icone: 'file-medical',
                ressource: 'api/demande-prise-en-charges',
                critere: 'etablissementSanteId',
                id,
                route: '/demande-prise-en-charge',
              },
            ]
          : [];
    }
  }

  compter(liens: Lien[]): Observable<Rattachement[]> {
    if (!liens.length) {
      return of([]);
    }
    return forkJoin(
      liens.map(lien =>
        this.http
          .get<number>(`${serverApiUrl}${lien.ressource}/count`, {
            params: createRequestOption({ [`${lien.critere}.equals`]: lien.id }),
          })
          .pipe(
            catchError(() => of(null)),
            map(nombre => ({ ...lien, nombre })),
          ),
      ),
    );
  }

  /** La région à laquelle le serveur borne ce compte, ou `null` pour une portée nationale. */
  private regionImposee(): number | null {
    return this.accountService.hasAnyAuthority(Authority.ADMIN) ? null : (this.accountService.account()?.region?.id ?? null);
  }

  private a(droit: Action): boolean {
    return this.accountService.hasAnyAuthority([droit, Authority.ADMIN]);
  }
}

/** « 1 agent », « 12 agents ». */
export function effectif({ nombre, singulier, pluriel }: Rattachement): string {
  return `${(nombre ?? 0).toLocaleString('fr-FR')} ${(nombre ?? 0) > 1 ? pluriel : singulier}`;
}
