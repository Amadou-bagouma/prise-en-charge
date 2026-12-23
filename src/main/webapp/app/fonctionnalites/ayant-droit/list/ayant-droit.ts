import { NgClass } from '@angular/common';
import { HttpHeaders, HttpResponse } from '@angular/common/http';
import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Data, ParamMap, Router, RouterLink } from '@angular/router';

import { FontAwesomeModule } from '@fortawesome/angular-fontawesome';
import { NgbDropdown, NgbDropdownItem, NgbDropdownMenu, NgbDropdownToggle } from '@ng-bootstrap/ng-bootstrap/dropdown';
import { NgbModal } from '@ng-bootstrap/ng-bootstrap/modal';
import { NgbPagination } from '@ng-bootstrap/ng-bootstrap/pagination';
import { Observable, combineLatest, filter, map, tap } from 'rxjs';

import { DEFAULT_SORT_DATA, ITEMS_PER_PAGE, ITEM_DELETED_EVENT, PAGE_HEADER, SORT, TOTAL_COUNT_RESPONSE_HEADER } from 'app/config';
import { Alert, AlertError } from 'app/shared/alert';
import { ConfirmService } from 'app/shared/confirm';
import { HasAnyAuthorityDirective, LienPermisPipe } from 'app/shared/auth';
import { FormatMediumDatePipe } from 'app/shared/date';
import { Filter, FilterOption, FilterOptions, IFilterOption, IFilterOptions } from 'app/shared/filter';
import { TranslateDirective } from 'app/shared/language';
import { ItemCount } from 'app/shared/pagination';
import { SortByDirective, SortDirective, SortService, type SortState, sortStateSignal } from 'app/shared/sort';
import { AccountService } from 'app/core/auth/account.service';
import { Action } from 'app/shared/jhipster/actions.constants';
import { Authority } from 'app/shared/jhipster/constants';
import { IAyantDroit } from '../ayant-droit.model';
import { enSaisie, libelleValidation, tonValidation } from '../validation-rattachement';
import { AyantDroitDeleteDialog } from '../delete/ayant-droit-delete-dialog';
import { AyantDroitService } from '../service/ayant-droit.service';
import { ExportTableau } from 'app/shared/export/export-tableau';
import { Squelette, garderPendantChargement } from 'app/shared/squelette';

@Component({
  selector: 'jhi-ayant-droit',
  templateUrl: './ayant-droit.html',
  imports: [
    LienPermisPipe,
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
export class AyantDroit {
  readonly peutExporter = computed(() => this.accountService.hasAnyAuthority([Action.AYANT_DROIT_EXPORTER, Authority.ADMIN]));
  readonly ayantDroits = signal<IAyantDroit[]>([]);

  sortState = sortStateSignal({});
  filters: IFilterOptions = new FilterOptions();
  readonly searchTerm = signal('');
  readonly matriculeAgent = signal('');
  private readonly searchFilterName = 'nom.contains';

  readonly itemsPerPage = signal(ITEMS_PER_PAGE);
  readonly totalItems = signal(0);
  readonly page = signal(1);

  readonly router = inject(Router);
  protected readonly ayantDroitService = inject(AyantDroitService);
  protected readonly confirmService = inject(ConfirmService);
  // eslint-disable-next-line @typescript-eslint/member-ordering
  readonly isLoading = this.ayantDroitService.ayantDroitsResource.isLoading;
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

  /** Le contrôle RH prononce la vérification ; les autres la lisent. */
  readonly peutVerifier = computed(() => this.accountService.hasAnyAuthority([Action.AYANT_DROIT_VALIDER, Authority.ADMIN]));

  /** Les lignes d'une page d'export, avec les mêmes critères que la liste. */
  readonly chargerPourExport = (criteres: Record<string, unknown>): Observable<HttpResponse<IAyantDroit[]>> =>
    this.ayantDroitService.query(criteres);

  constructor() {
    effect(() => {
      const headers = this.ayantDroitService.ayantDroitsResource.headers();
      if (headers) {
        this.fillComponentAttributesFromResponseHeader(headers);
      }
    });
    garderPendantChargement(
      this.ayantDroits,
      () => this.fillComponentAttributesFromResponseBody([...this.ayantDroitService.ayantDroits()]),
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

  trackId = (item: IAyantDroit): number => this.ayantDroitService.getAyantDroitIdentifier(item);

  libelleValidation = (ayantDroit: IAyantDroit): string => libelleValidation(ayantDroit.statutValidation);

  tonValidation = (ayantDroit: IAyantDroit): string => tonValidation(ayantDroit.statutValidation);

  /** Vrai tant que le rattachement est à vérifier — l'action n'a plus de sens ensuite. */
  estAVerifier = (ayantDroit: IAyantDroit): boolean => enSaisie(ayantDroit.statutValidation);

  /**
   * Vrai tant que la suppression reste un geste de correction de saisie.
   *
   * Une fois le rattachement vérifié, des dossiers ont pu s'appuyer dessus : il ne peut plus être
   * supprimé, même par l'administration. Il se radie depuis sa fiche.
   */
  estSupprimable = (ayantDroit: IAyantDroit): boolean => enSaisie(ayantDroit.statutValidation);

  /** Déclare le rattachement vérifié, puis recharge : la liste doit montrer ce qui a été fait. */
  valider(ayantDroit: IAyantDroit): void {
    if (!ayantDroit.id) {
      return;
    }
    const identite = [ayantDroit.prenom, ayantDroit.nom].filter(Boolean).join(' ') || ayantDroit.codeAyantDroit || 'cet ayant droit';
    this.confirmService
      .confirmer({
        titre: 'Valider le rattachement',
        message: `Vous confirmez que ${identite} est bien rattaché à son agent.`,
        libelleConfirmer: 'Valider le rattachement',
      })
      .subscribe(() => this.ayantDroitService.valider(ayantDroit.id!).subscribe(() => this.load()));
  }

  delete(ayantDroit: IAyantDroit): void {
    const modalRef = this.modalService.open(AyantDroitDeleteDialog, { size: 'lg', backdrop: 'static' });
    modalRef.componentInstance.ayantDroit = ayantDroit;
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
    this.matriculeAgent.set(params.get('matriculeAgent') ?? '');
  }

  protected fillComponentAttributesFromResponseBody(data: IAyantDroit[]): IAyantDroit[] {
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
      sansPhoto: true,
      sort: this.sortService.buildSortParam(this.sortState()),
    };
    for (const filterOption of this.filters.filterOptions) {
      queryObject[filterOption.name] = filterOption.values;
    }
    if (this.matriculeAgent().trim()) queryObject.matriculeAgent = this.matriculeAgent().trim();
    this.ayantDroitService.ayantDroitsParams.set(queryObject);
  }

  protected handleNavigation(page: number, sortState: SortState, filterOptions?: IFilterOption[]): void {
    const queryParamsObj: any = {
      page,
      size: this.itemsPerPage(),
      sort: this.sortService.buildSortParam(sortState),
      matriculeAgent: this.matriculeAgent().trim() || null,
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
