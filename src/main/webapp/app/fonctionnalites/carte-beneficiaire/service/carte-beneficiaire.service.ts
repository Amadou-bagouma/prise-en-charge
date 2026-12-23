import { HttpClient, HttpResponse, httpResource } from '@angular/common/http';
import { Service, computed, inject, signal } from '@angular/core';

import dayjs from 'dayjs/esm';
import { EMPTY, Observable, expand, map } from 'rxjs';

import { DATE_FORMAT, TOTAL_COUNT_RESPONSE_HEADER, serverApiUrl } from 'app/config';
import { createRequestOption } from 'app/core/request';
import {
  ICarteBeneficiaire,
  ICarteImprimable,
  ICartesAViser,
  ILotCartes,
  IPremieresCartes,
  NewCarteBeneficiaire,
} from '../carte-beneficiaire.model';

export type PartialUpdateCarteBeneficiaire = Partial<ICarteBeneficiaire> & Pick<ICarteBeneficiaire, 'id'>;

type RestOf<T extends ICarteBeneficiaire | NewCarteBeneficiaire> = Omit<T, 'dateDebutValidite' | 'dateFinValidite' | 'dateEmission'> & {
  dateDebutValidite?: string | null;
  dateFinValidite?: string | null;
  dateEmission?: string | null;
};

export type RestCarteBeneficiaire = RestOf<ICarteBeneficiaire>;

type RestCarteImprimable = Omit<ICarteImprimable, 'dateDebutValidite' | 'dateFinValidite' | 'dateNaissance'> & {
  dateDebutValidite?: string | null;
  dateFinValidite?: string | null;
  dateNaissance?: string | null;
};

/** Un lot de cartes à imprimer, et le nombre total de cartes de la région. */
export interface LotCartes {
  cartes: ICarteImprimable[];
  page: number;
  total: number;
}

/** Les photos voyagent avec les cartes : le serveur refuse les lots plus grands. */
const TAILLE_LOT = 50;

export type NewRestCarteBeneficiaire = RestOf<NewCarteBeneficiaire>;

export type PartialUpdateRestCarteBeneficiaire = RestOf<PartialUpdateCarteBeneficiaire>;

@Service()
export class CarteBeneficiairesService {
  readonly carteBeneficiairesParams = signal<
    Record<string, string | number | boolean | readonly (string | number | boolean)[]> | undefined
  >(undefined);
  readonly carteBeneficiairesResource = httpResource<RestCarteBeneficiaire[]>(() => {
    const params = this.carteBeneficiairesParams();
    if (!params) {
      return undefined;
    }
    return { url: this.resourceUrl, params };
  });
  /**
   * This signal holds the list of carteBeneficiaire that have been fetched. It is updated when the carteBeneficiairesResource emits a new value.
   * In case of error while fetching the carteBeneficiaires, the signal is set to an empty array.
   */
  readonly carteBeneficiaires = computed(() =>
    (this.carteBeneficiairesResource.hasValue() ? this.carteBeneficiairesResource.value() : []).map(item =>
      this.convertValueFromServer(item),
    ),
  );
  protected readonly resourceUrl = `${serverApiUrl}api/carte-beneficiaires`;

  protected convertValueFromServer(restCarteBeneficiaire: RestCarteBeneficiaire): ICarteBeneficiaire {
    return {
      ...restCarteBeneficiaire,
      dateDebutValidite: restCarteBeneficiaire.dateDebutValidite ? dayjs(restCarteBeneficiaire.dateDebutValidite) : undefined,
      dateFinValidite: restCarteBeneficiaire.dateFinValidite ? dayjs(restCarteBeneficiaire.dateFinValidite) : undefined,
      dateEmission: restCarteBeneficiaire.dateEmission ? dayjs(restCarteBeneficiaire.dateEmission) : undefined,
    };
  }
}

@Service()
export class CarteBeneficiaireService extends CarteBeneficiairesService {
  protected readonly http = inject(HttpClient);

  create(carteBeneficiaire: NewCarteBeneficiaire): Observable<ICarteBeneficiaire> {
    const copy = this.convertValueFromClient(carteBeneficiaire);
    return this.http.post<RestCarteBeneficiaire>(this.resourceUrl, copy).pipe(map(res => this.convertResponseFromServer(res)));
  }

  update(carteBeneficiaire: ICarteBeneficiaire): Observable<ICarteBeneficiaire> {
    const copy = this.convertValueFromClient(carteBeneficiaire);
    return this.http
      .put<RestCarteBeneficiaire>(`${this.resourceUrl}/${encodeURIComponent(this.getCarteBeneficiaireIdentifier(carteBeneficiaire))}`, copy)
      .pipe(map(res => this.convertResponseFromServer(res)));
  }

  partialUpdate(carteBeneficiaire: PartialUpdateCarteBeneficiaire): Observable<ICarteBeneficiaire> {
    const copy = this.convertValueFromClient(carteBeneficiaire);
    return this.http
      .patch<RestCarteBeneficiaire>(
        `${this.resourceUrl}/${encodeURIComponent(this.getCarteBeneficiaireIdentifier(carteBeneficiaire))}`,
        copy,
      )
      .pipe(map(res => this.convertResponseFromServer(res)));
  }

  /**
   * Établit une carte pour un bénéficiaire.
   *
   * Seul le bénéficiaire est envoyé : le numéro, la période de validité et la date d'émission
   * sont posés par le serveur. Les laisser saisir ouvrait la porte à deux cartes du même
   * numéro, et c'est au guichet qu'on l'aurait découvert.
   */
  generer(typeBeneficiaire: 'AGENT' | 'AYANT_DROIT', beneficiaireId: number): Observable<ICarteBeneficiaire> {
    return this.http
      .post<RestCarteBeneficiaire>(`${this.resourceUrl}/generer`, null, { params: { typeBeneficiaire, beneficiaireId } })
      .pipe(map(res => this.convertResponseFromServer(res)));
  }

  valider(id: number): Observable<ICarteBeneficiaire> {
    return this.http
      .post<RestCarteBeneficiaire>(`${this.resourceUrl}/${encodeURIComponent(id)}/valider`, null)
      .pipe(map(res => this.convertResponseFromServer(res)));
  }

  find(id: number): Observable<ICarteBeneficiaire> {
    return this.http
      .get<RestCarteBeneficiaire>(`${this.resourceUrl}/${encodeURIComponent(id)}`)
      .pipe(map(res => this.convertResponseFromServer(res)));
  }

  query(req?: any): Observable<HttpResponse<ICarteBeneficiaire[]>> {
    const options = createRequestOption(req);
    return this.http
      .get<RestCarteBeneficiaire[]>(this.resourceUrl, { params: options, observe: 'response' })
      .pipe(map(res => res.clone({ body: this.convertResponseArrayFromServer(res.body!) })));
  }

  /**
   * Les cartes imprimables d'une région, lot après lot jusqu'à la dernière.
   *
   * @param regionId la région, ou `null` pour celle du compte connecté.
   */
  cartesDeLaRegion(regionId: number | null): Observable<LotCartes> {
    return this.lotDeLaRegion(regionId, 0).pipe(
      expand(lot => ((lot.page + 1) * TAILLE_LOT < lot.total ? this.lotDeLaRegion(regionId, lot.page + 1) : EMPTY)),
    );
  }

  /** Le nombre de premières cartes à établir dans une région, avant de confirmer. */
  apercuPremieresCartes(regionId: number | null): Observable<IPremieresCartes> {
    return this.http.get<IPremieresCartes>(`${this.resourceUrl}/premieres-cartes`, { params: this.paramsRegion(regionId) });
  }

  /**
   * Établit les premières cartes d'une région, lot après lot jusqu'au dernier.
   *
   * @param regionId la région, ou `null` pour celle du compte connecté.
   */
  etablirPremieresCartes(regionId: number | null): Observable<ILotCartes> {
    return this.lotPremieresCartes(regionId, 0).pipe(
      expand(lot => (lot.suivant === null ? EMPTY : this.lotPremieresCartes(regionId, lot.suivant))),
    );
  }

  /** Les visas que le compte connecté peut donner dans une région, et combien de cartes les attendent. */
  cartesAViser(regionId: number | null): Observable<ICartesAViser[]> {
    return this.http.get<ICartesAViser[]>(`${this.resourceUrl}/visas-region`, { params: this.paramsRegion(regionId) });
  }

  /** Donne un visa aux cartes annoncées, lot après lot jusqu'au dernier. */
  viserCartes(regionId: number | null, etape: ICartesAViser['etape'], derniere: number): Observable<ILotCartes> {
    const lot = (apres: number): Observable<ILotCartes> =>
      this.http.post<ILotCartes>(`${this.resourceUrl}/visas-region`, null, {
        params: { ...this.paramsRegion(regionId), etape, derniere, apres },
      });
    return lot(0).pipe(expand(fait => (fait.suivant === null ? EMPTY : lot(fait.suivant))));
  }

  delete(id: number): Observable<undefined> {
    return this.http.delete<undefined>(`${this.resourceUrl}/${encodeURIComponent(id)}`);
  }

  getCarteBeneficiaireIdentifier(carteBeneficiaire: Pick<ICarteBeneficiaire, 'id'>): number {
    return carteBeneficiaire.id;
  }

  compareCarteBeneficiaire(o1: Pick<ICarteBeneficiaire, 'id'> | null, o2: Pick<ICarteBeneficiaire, 'id'> | null): boolean {
    return o1 && o2 ? this.getCarteBeneficiaireIdentifier(o1) === this.getCarteBeneficiaireIdentifier(o2) : o1 === o2;
  }

  addCarteBeneficiaireToCollectionIfMissing<Type extends Pick<ICarteBeneficiaire, 'id'>>(
    carteBeneficiaireCollection: Type[],
    ...carteBeneficiairesToCheck: (Type | null | undefined)[]
  ): Type[] {
    const carteBeneficiaires: Type[] = carteBeneficiairesToCheck.filter(
      carteBeneficiaireItem => carteBeneficiaireItem !== null && carteBeneficiaireItem !== undefined,
    );
    if (carteBeneficiaires.length > 0) {
      const carteBeneficiaireCollectionIdentifiers = carteBeneficiaireCollection.map(carteBeneficiaireItem =>
        this.getCarteBeneficiaireIdentifier(carteBeneficiaireItem),
      );
      const carteBeneficiairesToAdd = carteBeneficiaires.filter(carteBeneficiaireItem => {
        const carteBeneficiaireIdentifier = this.getCarteBeneficiaireIdentifier(carteBeneficiaireItem);
        if (carteBeneficiaireCollectionIdentifiers.includes(carteBeneficiaireIdentifier)) {
          return false;
        }
        carteBeneficiaireCollectionIdentifiers.push(carteBeneficiaireIdentifier);
        return true;
      });
      return [...carteBeneficiairesToAdd, ...carteBeneficiaireCollection];
    }
    return carteBeneficiaireCollection;
  }

  protected convertValueFromClient<T extends ICarteBeneficiaire | NewCarteBeneficiaire | PartialUpdateCarteBeneficiaire>(
    carteBeneficiaire: T,
  ): RestOf<T> {
    return {
      ...carteBeneficiaire,
      dateDebutValidite: carteBeneficiaire.dateDebutValidite?.format(DATE_FORMAT) ?? null,
      dateFinValidite: carteBeneficiaire.dateFinValidite?.format(DATE_FORMAT) ?? null,
      dateEmission: carteBeneficiaire.dateEmission?.format(DATE_FORMAT) ?? null,
    };
  }

  protected convertResponseFromServer(res: RestCarteBeneficiaire): ICarteBeneficiaire {
    return this.convertValueFromServer(res);
  }

  protected convertResponseArrayFromServer(res: RestCarteBeneficiaire[]): ICarteBeneficiaire[] {
    return res.map(item => this.convertValueFromServer(item));
  }

  private paramsRegion(regionId: number | null): Record<string, number> {
    return regionId === null ? {} : { regionId };
  }

  private lotPremieresCartes(regionId: number | null, apres: number): Observable<ILotCartes> {
    return this.http.post<ILotCartes>(`${this.resourceUrl}/premieres-cartes`, null, {
      params: { ...this.paramsRegion(regionId), apres },
    });
  }

  private lotDeLaRegion(regionId: number | null, page: number): Observable<LotCartes> {
    const params = createRequestOption({ page, size: TAILLE_LOT, ...(regionId === null ? {} : { regionId }) });
    return this.http.get<RestCarteImprimable[]>(`${this.resourceUrl}/impression-region`, { params, observe: 'response' }).pipe(
      map(res => ({
        page,
        total: Number(res.headers.get(TOTAL_COUNT_RESPONSE_HEADER) ?? 0),
        cartes: (res.body ?? []).map(carte => ({
          ...carte,
          dateDebutValidite: carte.dateDebutValidite ? dayjs(carte.dateDebutValidite) : null,
          dateFinValidite: carte.dateFinValidite ? dayjs(carte.dateFinValidite) : null,
          dateNaissance: carte.dateNaissance ? dayjs(carte.dateNaissance) : null,
        })),
      })),
    );
  }
}
