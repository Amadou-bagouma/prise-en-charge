import { NgClass } from '@angular/common';
import { HttpHeaders, HttpResponse } from '@angular/common/http';
import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Data, ParamMap, Router, RouterLink } from '@angular/router';

import { FontAwesomeModule } from '@fortawesome/angular-fontawesome';
import { NgbModal } from '@ng-bootstrap/ng-bootstrap/modal';
import { NgbDropdown, NgbDropdownItem, NgbDropdownMenu, NgbDropdownToggle } from '@ng-bootstrap/ng-bootstrap/dropdown';
import { NgbPagination } from '@ng-bootstrap/ng-bootstrap/pagination';
import { Observable, combineLatest, filter, map, tap } from 'rxjs';

import { DEFAULT_SORT_DATA, ITEMS_PER_PAGE, ITEM_DELETED_EVENT, PAGE_HEADER, SORT, TOTAL_COUNT_RESPONSE_HEADER } from 'app/config';
import { Alert, AlertError } from 'app/shared/alert';
import { AccountService } from 'app/core/auth/account.service';
import { HasAnyAuthorityDirective } from 'app/shared/auth';
import { FormatMediumDatePipe } from 'app/shared/date';
import { Filter, FilterOption, FilterOptions, IFilterOption, IFilterOptions } from 'app/shared/filter';
import { TranslateDirective } from 'app/shared/language';
import { Action } from 'app/shared/jhipster/actions.constants';
import { Authority } from 'app/shared/jhipster/constants';
import { ItemCount } from 'app/shared/pagination';
import { SortByDirective, SortDirective, SortService, type SortState, sortStateSignal } from 'app/shared/sort';
import { ICarteBeneficiaire } from '../carte-beneficiaire.model';
import { libelleValidite, tonValidite } from '../validite';
import { CarteBeneficiaireDeleteDialog } from '../delete/carte-beneficiaire-delete-dialog';
import { CarteBeneficiaireService } from '../service/carte-beneficiaire.service';
import { ExportTableau } from 'app/shared/export/export-tableau';
import { Squelette, garderPendantChargement } from 'app/shared/squelette';

@Component({
  selector: 'jhi-carte-beneficiaire',
  templateUrl: './carte-beneficiaire.html',
  imports: [
    Squelette,
    ExportTableau,
    HasAnyAuthorityDirective,
    NgClass,
    RouterLink,
    FontAwesomeModule,
    AlertError,
    Alert,
    SortDirective,
    SortByDirective,
    TranslateDirective,
    FormatMediumDatePipe,
    Filter,
    NgbDropdown,
    NgbDropdownItem,
    NgbDropdownMenu,
    NgbDropdownToggle,
    NgbPagination,
    ItemCount,
  ],
})
export class CarteBeneficiaire {
  readonly peutExporter = computed(() => this.accountService.hasAnyAuthority([Action.CARTE_CONSULTER, Authority.ADMIN]));
  /** Un compte borné à son espace personnel imprime sa carte, pas celles de sa région. */
  readonly peutImprimerRegion = computed(
    () =>
      this.accountService.hasAnyAuthority(Authority.ADMIN) ||
      (this.accountService.hasAnyAuthority(Action.CARTE_IMPRIMER) &&
        (!this.accountService.hasAnyAuthority(Action.ESPACE_AGENT) ||
          this.accountService.hasAnyAuthority([Authority.VERIFICATEUR_RH, Authority.VALIDATEUR_DRH, Authority.VALIDATEUR_INFIRMERIE]))),
  );
  readonly carteBeneficiaires = signal<ICarteBeneficiaire[]>([]);

  sortState = sortStateSignal({});
  filters: IFilterOptions = new FilterOptions();

  /**
   * Le critère de recherche libre.
   *
   * Il est envoyé au serveur comme les autres filtres : chercher dans les lignes déjà reçues ne
   * chercherait que dans la page affichée, et annoncerait « aucun résultat » pour une fiche qui
   * se trouve à la page suivante.
   */
  readonly searchTerm = signal('');
  readonly validite = signal('');
  readonly statutValidation = signal('');
  private readonly searchFilterName = 'numeroCarte.contains';

  readonly itemsPerPage = signal(ITEMS_PER_PAGE);
  readonly totalItems = signal(0);
  readonly page = signal(1);

  readonly router = inject(Router);
  protected readonly carteBeneficiaireService = inject(CarteBeneficiaireService);
  // eslint-disable-next-line @typescript-eslint/member-ordering
  readonly isLoading = this.carteBeneficiaireService.carteBeneficiairesResource.isLoading;
  protected readonly activatedRoute = inject(ActivatedRoute);
  protected readonly activatedRouteState = toSignal(
    combineLatest([this.activatedRoute.queryParamMap, this.activatedRoute.data]).pipe(
      map(([queryParamMap, data]) => ({ queryParamMap, data })),
    ),
    { initialValue: { queryParamMap: this.activatedRoute.snapshot.queryParamMap, data: this.activatedRoute.snapshot.data } },
  );
  protected readonly sortService = inject(SortService);
  protected readonly filterOptions = toSignal(this.filters.filterChanges);
  protected modalService = inject(NgbModal);
  protected readonly accountService = inject(AccountService);

  readonly peutViser = (): boolean => this.accountService.hasAnyAuthority([Action.CARTE_VALIDER_DRH_1, Action.CARTE_VALIDER_DRH_2]);

  readonly peutCreer = (): boolean =>
    this.accountService.hasAnyAuthority(Action.CARTE_CREER) && this.accountService.hasAnyAuthority(Authority.VALIDATEUR_DRH);

  libelleValidation(carte: ICarteBeneficiaire): string {
    switch (carte.statutValidation) {
      case 'EN_ATTENTE_VALIDATION_DRH_1':
        return 'Premier visa DRH en attente';
      case 'EN_ATTENTE_VALIDATION_DRH_2':
        return 'Second visa DRH en attente';
      case 'VALIDEE':
        return 'Validée';
      default:
        return 'Inconnu';
    }
  }

  changerCritere(nom: 'validite' | 'statutValidation', valeur: string): void {
    if (nom === 'validite') this.validite.set(valeur);
    else this.statutValidation.set(valeur);
    this.handleNavigation(1, this.sortState(), this.filters.filterOptions);
  }

  /** Les lignes d'une page d'export, avec les mêmes critères que la liste. */
  readonly chargerPourExport = (criteres: Record<string, unknown>): Observable<HttpResponse<ICarteBeneficiaire[]>> =>
    this.carteBeneficiaireService.query(criteres);

  constructor() {
    effect(() => {
      const headers = this.carteBeneficiaireService.carteBeneficiairesResource.headers();
      if (headers) {
        this.fillComponentAttributesFromResponseHeader(headers);
      }
    });
    garderPendantChargement(
      this.carteBeneficiaires,
      () => this.fillComponentAttributesFromResponseBody([...this.carteBeneficiaireService.carteBeneficiaires()]),
      this.isLoading,
    );
    effect(() => {
      const activatedRouteState = this.activatedRouteState();
      untracked(() => {
        // Only watch for route changes. Other signals should be ignored.
        this.fillComponentAttributeFromRoute(activatedRouteState.queryParamMap, activatedRouteState.data);
        this.load();
      });
    });

    effect(() => {
      const filterOptions = this.filterOptions();
      if (filterOptions) {
        untracked(() => {
          // Only watch for filter changes. Other signals should be ignored.
          this.handleNavigation(1, this.sortState(), filterOptions);
        });
      }
    });
  }

  trackId = (item: ICarteBeneficiaire): number => this.carteBeneficiaireService.getCarteBeneficiaireIdentifier(item);

  /** Le mot qui dit si la carte est utilisable aujourd'hui. */
  libelleValidite = libelleValidite;

  /** Le ton correspondant, du système de design. */
  tonValidite = tonValidite;

  delete(carteBeneficiaire: ICarteBeneficiaire): void {
    if (carteBeneficiaire.statutValidation === 'VALIDEE') {
      return;
    }
    const modalRef = this.modalService.open(CarteBeneficiaireDeleteDialog, { size: 'lg', backdrop: 'static' });
    modalRef.componentInstance.carteBeneficiaire = carteBeneficiaire;
    // unsubscribe not needed because closed completes on modal close
    modalRef.closed
      .pipe(
        filter(reason => reason === ITEM_DELETED_EVENT),
        tap(() => this.load()),
      )
      .subscribe();
  }

  load(): void {
    this.queryBackend();
  }

  navigateToWithComponentValues(event: SortState): void {
    this.handleNavigation(this.page(), event, this.filters.filterOptions);
  }

  navigateToPage(page: number): void {
    this.handleNavigation(page, this.sortState(), this.filters.filterOptions);
  }

  /** Applique le critère de recherche, en repartant de la première page. */
  search(): void {
    const term = this.searchTerm().trim();
    const otherFilters = this.filters.filterOptions.filter(option => option.name !== this.searchFilterName);
    const filterOptions = term ? [...otherFilters, new FilterOption(this.searchFilterName, [term])] : otherFilters;
    this.handleNavigation(1, this.sortState(), filterOptions);
  }

  protected fillComponentAttributeFromRoute(params: ParamMap, data: Data): void {
    const page = params.get(PAGE_HEADER);
    this.page.set(+(page ?? 1));
    this.sortState.set(this.sortService.parseSortParam(params.get(SORT) ?? data[DEFAULT_SORT_DATA]));
    this.filters.initializeFromParams(params);
    this.searchTerm.set(this.filters.filterOptions.find(option => option.name === this.searchFilterName)?.values[0] ?? '');
    this.validite.set(params.get('validite') ?? '');
    this.statutValidation.set(params.get('statutValidation') ?? '');
  }

  protected fillComponentAttributesFromResponseBody(data: ICarteBeneficiaire[]): ICarteBeneficiaire[] {
    return data;
  }

  protected fillComponentAttributesFromResponseHeader(headers: HttpHeaders): void {
    this.totalItems.set(Number(headers.get(TOTAL_COUNT_RESPONSE_HEADER)));
  }

  protected queryBackend(): void {
    const pageToLoad: number = this.page();
    const queryObject: any = {
      page: pageToLoad - 1,
      size: this.itemsPerPage(),
      eagerload: true,
      sort: this.sortService.buildSortParam(this.sortState()),
    };
    for (const filterOption of this.filters.filterOptions) {
      queryObject[filterOption.name] = filterOption.values;
    }
    if (this.validite()) queryObject.validite = this.validite();
    if (this.statutValidation()) queryObject.statutValidation = this.statutValidation();
    this.carteBeneficiaireService.carteBeneficiairesParams.set(queryObject);
  }

  protected handleNavigation(page: number, sortState: SortState, filterOptions?: IFilterOption[]): void {
    const queryParamsObj: any = {
      page,
      size: this.itemsPerPage(),
      sort: this.sortService.buildSortParam(sortState),
      validite: this.validite() || null,
      statutValidation: this.statutValidation() || null,
    };

    if (filterOptions) {
      for (const filterOption of filterOptions) {
        queryParamsObj[filterOption.nameAsQueryParam()] = filterOption.values;
      }
    }

    this.router.navigate(['./'], {
      relativeTo: this.activatedRoute,
      queryParams: queryParamsObj,
    });
  }
}
