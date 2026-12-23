import { HttpHeaders, HttpResponse } from '@angular/common/http';
import { NgClass } from '@angular/common';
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
import { AccountService } from 'app/core/auth';
import { ConfirmService } from 'app/shared/confirm';
import { HasAnyAuthorityDirective, LienPermisPipe, voitReferentiel } from 'app/shared/auth';
import { Filter, FilterOption, FilterOptions, IFilterOption, IFilterOptions } from 'app/shared/filter';
import { TranslateDirective } from 'app/shared/language';
import { ItemCount } from 'app/shared/pagination';
import { SortByDirective, SortDirective, SortService, type SortState, sortStateSignal } from 'app/shared/sort';
import { IAgent } from '../agent.model';
import { enSaisieAgent, libelleValidationAgent, tonValidationAgent } from '../validation-agent';
import { AgentDeleteDialog } from '../delete/agent-delete-dialog';
import { AgentService } from '../service/agent.service';
import { IDirection } from 'app/fonctionnalites/direction/direction.model';
import { DirectionService } from 'app/fonctionnalites/direction/service/direction.service';
import { IFonction } from 'app/fonctionnalites/fonction/fonction.model';
import { FonctionService } from 'app/fonctionnalites/fonction/service/fonction.service';
import { IGestion } from 'app/fonctionnalites/gestion/gestion.model';
import { GestionService } from 'app/fonctionnalites/gestion/service/gestion.service';
import { Action } from 'app/shared/jhipster/actions.constants';
import { Authority } from 'app/shared/jhipster/constants';
import { ExportTableau } from 'app/shared/export/export-tableau';
import { Squelette, garderPendantChargement } from 'app/shared/squelette';

@Component({
  selector: 'jhi-agent',
  templateUrl: './agent.html',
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
    Filter,
    NgbDropdown,
    NgbDropdownItem,
    NgbDropdownMenu,
    NgbDropdownToggle,
    NgbPagination,
    ItemCount,
  ],
})
export class Agent {
  readonly peutExporter = computed(() => this.accountService.hasAnyAuthority([Action.AGENT_EXPORTER, Authority.ADMIN]));
  readonly peutValider = computed(() => this.accountService.hasAnyAuthority([Authority.VERIFICATEUR_RH, Authority.ADMIN]));
  readonly agents = signal<IAgent[]>([]);

  sortState = sortStateSignal({});
  filters: IFilterOptions = new FilterOptions();
  readonly searchTerm = signal('');
  readonly fonctions = signal<IFonction[]>([]);
  readonly directions = signal<IDirection[]>([]);
  readonly gestions = signal<IGestion[]>([]);

  readonly itemsPerPage = signal(ITEMS_PER_PAGE);
  readonly totalItems = signal(0);
  readonly page = signal(1);

  readonly router = inject(Router);
  protected readonly agentService = inject(AgentService);
  // eslint-disable-next-line @typescript-eslint/member-ordering
  readonly isLoading = this.agentService.agentsResource.isLoading;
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
  protected readonly confirmService = inject(ConfirmService);
  private readonly fonctionService = inject(FonctionService);
  private readonly directionService = inject(DirectionService);
  private readonly gestionService = inject(GestionService);

  /** La direction et la gestion ne mènent à leur fiche que pour qui voit le référentiel. */
  // eslint-disable-next-line @typescript-eslint/member-ordering
  readonly voitReferentiel = computed(() => voitReferentiel(this.accountService));

  /** Les lignes d'une page d'export, avec les mêmes critères que la liste. */
  readonly chargerPourExport = (criteres: Record<string, unknown>): Observable<HttpResponse<IAgent[]>> => this.agentService.query(criteres);

  constructor() {
    effect(() => {
      const headers = this.agentService.agentsResource.headers();
      if (headers) {
        this.fillComponentAttributesFromResponseHeader(headers);
      }
    });
    this.chargerOptionsFiltres();
    garderPendantChargement(
      this.agents,
      () => this.fillComponentAttributesFromResponseBody([...this.agentService.agents()]),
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

  trackId = (item: IAgent): number => this.agentService.getAgentIdentifier(item);

  libelleValidation = (agent: IAgent): string => libelleValidationAgent(agent.statutValidation);

  tonValidation = (agent: IAgent): string => tonValidationAgent(agent.statutValidation);

  estAVerifier = (agent: IAgent): boolean => enSaisieAgent(agent.statutValidation);

  valider(agent: IAgent): void {
    const nomComplet = [agent.prenom, agent.nom].filter(Boolean).join(' ');
    const identite = nomComplet.length > 0 ? nomComplet : (agent.matricule ?? 'cet agent');
    this.confirmService
      .confirmer({
        titre: 'Valider le dossier',
        message: `Vous confirmez que le dossier de ${identite} a été vérifié sur pièces.`,
        libelleConfirmer: 'Valider le dossier',
      })
      .subscribe(() => this.agentService.valider(agent.id).subscribe(() => this.load()));
  }

  delete(agent: IAgent): void {
    const modalRef = this.modalService.open(AgentDeleteDialog, { size: 'lg', backdrop: 'static' });
    modalRef.componentInstance.agent = agent;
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
    this.handleNavigation(1, this.sortState(), this.filters.filterOptions);
  }

  valeurFiltre(nom: string): string {
    return this.filters.filterOptions.find(option => option.name === nom)?.values[0] ?? '';
  }

  definirFiltre(nom: string, valeur: string): void {
    const autresFiltres = this.filters.filterOptions.filter(option => option.name !== nom);
    if (valeur) autresFiltres.push(new FilterOption(nom, [valeur]));
    this.handleNavigation(1, this.sortState(), autresFiltres);
  }

  /** « Né vers », date exacte ou à préciser : trois réponses à une seule question, pour deux critères du serveur. */
  filtreNaissance(): string {
    if (this.valeurFiltre('naissanceAPreciser.equals') === 'true') {
      return 'aPreciser';
    }
    const neVers = this.valeurFiltre('neVers.equals');
    return neVers === 'true' ? 'vers' : neVers === 'false' ? 'exacte' : '';
  }

  definirFiltreNaissance(choix: string): void {
    const filtres = this.filters.filterOptions.filter(({ name }) => name !== 'neVers.equals' && name !== 'naissanceAPreciser.equals');
    if (choix === 'aPreciser') {
      filtres.push(new FilterOption('naissanceAPreciser.equals', ['true']));
    } else if (choix) {
      filtres.push(new FilterOption('neVers.equals', [String(choix === 'vers')]));
    }
    this.handleNavigation(1, this.sortState(), filtres);
  }

  protected fillComponentAttributeFromRoute(params: ParamMap, data: Data): void {
    const page = params.get(PAGE_HEADER);
    this.page.set(+(page ?? 1));
    this.sortState.set(this.sortService.parseSortParam(params.get(SORT) ?? data[DEFAULT_SORT_DATA]));
    this.filters.initializeFromParams(params);
    this.searchTerm.set(params.get('motCle') ?? '');
  }

  protected fillComponentAttributesFromResponseBody(data: IAgent[]): IAgent[] {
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
      sort: this.buildSortWithTieBreakers(),
    };
    for (const filterOption of this.filters.filterOptions) {
      queryObject[filterOption.name] = filterOption.values;
    }
    if (this.searchTerm().trim()) queryObject.motCle = this.searchTerm().trim();
    this.agentService.agentsParams.set(queryObject);
  }

  /**
   * Tri choisi, puis prenom quand on trie par nom, puis id : deux agents a egalite gardent
   * toujours le meme ordre, sinon ils peuvent changer de page d'un chargement a l'autre.
   */
  private buildSortWithTieBreakers(): string[] {
    const { predicate } = this.sortState();
    const sort = this.sortService.buildSortParam(this.sortState());
    if (predicate === 'nom') {
      sort.push('prenom,asc');
    }
    if (predicate !== 'id') {
      sort.push('id,asc');
    }
    return sort;
  }

  protected handleNavigation(page: number, sortState: SortState, filterOptions?: IFilterOption[]): void {
    const queryParamsObj: any = {
      page,
      size: this.itemsPerPage(),
      sort: this.sortService.buildSortParam(sortState),
      motCle: this.searchTerm().trim() || null,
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

  private chargerOptionsFiltres(): void {
    if (!this.voitReferentiel()) return;
    this.fonctionService.query({ size: 1000, sort: ['libelle,asc'] }).subscribe(reponse => this.fonctions.set(reponse.body ?? []));
    this.directionService.query({ size: 1000, sort: ['nom,asc'] }).subscribe(reponse => this.directions.set(reponse.body ?? []));
    this.gestionService.query({ size: 1000, sort: ['nom,asc'] }).subscribe(reponse => this.gestions.set(reponse.body ?? []));
  }
}
