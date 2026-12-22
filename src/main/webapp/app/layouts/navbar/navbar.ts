import { Component, OnInit, computed, effect, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink, RouterLinkActive } from '@angular/router';
import { filter, map, startWith } from 'rxjs';

import { FontAwesomeModule } from '@fortawesome/angular-fontawesome';
import { NgbCollapse } from '@ng-bootstrap/ng-bootstrap/collapse';
import { NgbDropdown, NgbDropdownMenu, NgbDropdownToggle } from '@ng-bootstrap/ng-bootstrap/dropdown';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';
import { environment } from 'environments/environment';

import { LANGUAGES } from 'app/config';
import { AccountService, StateStorageService } from 'app/core/auth';
import { Action } from 'app/shared/jhipster/actions.constants';
import { Authority } from 'app/shared/jhipster/constants';
import { ChargeTravailService } from 'app/layouts/charge-travail.service';
import { LayoutService } from 'app/layouts/layout.service';
import { ClocheNotifications } from 'app/layouts/notifications/cloche-notifications';
import { ProfileService } from 'app/layouts/profiles/profile.service';
import { LoginService } from 'app/login/login.service';
import { HasAnyAuthorityDirective, voitBeneficiaires, voitReferentiel } from 'app/shared/auth';
import { FindLanguageFromKeyPipe, TranslateDirective } from 'app/shared/language';

import ActiveMenuDirective from './active-menu.directive';

/** Les écrans des bénéficiaires : les personnes couvertes. */
const SEGMENTS_BENEFICIAIRES = ['agent', 'ayant-droit', 'carte-beneficiaire', 'fins-droit'];

/** Les écrans d'administration : comptes, habilitations, profils. */
const SEGMENTS_ADMINISTRATION = ['user-management', 'authority', 'profil', 'journal-audit', 'admin'];

/** Les écrans du référentiel, dans l'ordre du menu. */
const SEGMENTS_REFERENTIEL = ['etablissement-sante', 'type-soin', 'direction', 'gestion', 'fonction', 'region', 'parametre'];

@Component({
  selector: 'jhi-navbar',
  templateUrl: './navbar.html',
  styleUrl: './navbar.scss',
  imports: [
    ClocheNotifications,
    RouterLink,
    RouterLinkActive,
    FontAwesomeModule,
    NgbCollapse,
    NgbDropdown,
    NgbDropdownMenu,
    NgbDropdownToggle,
    HasAnyAuthorityDirective,
    ActiveMenuDirective,
    FindLanguageFromKeyPipe,
    TranslateDirective,
    TranslatePipe,
  ],
})
export default class Navbar implements OnInit {
  readonly inProduction = signal(true);
  readonly isNavbarCollapsed = signal(true);
  readonly entitiesCollapsed = signal(true);
  readonly adminCollapsed = signal(true);
  readonly referentielCollapsed = signal(true);
  readonly beneficiairesCollapsed = signal(true);
  readonly languages = LANGUAGES;
  readonly openAPIEnabled = signal(false);
  readonly version: string;
  protected readonly accountService = inject(AccountService);
  // eslint-disable-next-line @typescript-eslint/member-ordering
  readonly account = this.accountService.account;

  readonly layoutService = inject(LayoutService);
  readonly chargeTravail = inject(ChargeTravailService);

  /**
   * Vrai pour un compte qui n'a acces qu'a son propre espace.
   *
   * Sert a retirer du menu ce qui ne le concerne pas. Il ne protege rien : le serveur borne
   * deja ce que chaque ecran rapporte.
   */
  // eslint-disable-next-line @typescript-eslint/member-ordering
  readonly estAgent = computed(
    () => this.accountService.hasAnyAuthority(Action.ESPACE_AGENT) && !this.accountService.hasAnyAuthority(Authority.ADMIN),
  );

  /** Le groupe « Référentiel » du menu suit la même règle que l'accès à ses écrans. */
  // eslint-disable-next-line @typescript-eslint/member-ordering
  readonly voitReferentiel = computed(() => voitReferentiel(this.accountService));
  readonly voitBeneficiaires = computed(() => voitBeneficiaires(this.accountService));

  private readonly loginService = inject(LoginService);
  private readonly translateService = inject(TranslateService);
  private readonly stateStorageService = inject(StateStorageService);
  private readonly profileService = inject(ProfileService);
  private readonly router = inject(Router);

  /** Les segments de l'adresse : ils identifient l'écran courant dans le fil d'Ariane. */
  private readonly segments = toSignal(
    this.router.events.pipe(
      filter(evenement => evenement instanceof NavigationEnd),
      map(() => this.router.url),
      startWith(this.router.url),
      map(url => url.split('?')[0].split('/').filter(Boolean)),
    ),
    { initialValue: [] as string[] },
  );
  readonly segmentCourant = computed(() => this.segments()[0] ?? '');

  /** Sous la rubrique, ce que l'on y fait ; vide sur une liste, qui se suffit à elle-même. */
  readonly sousPage = computed(() => {
    const [rubrique, ...suite] = this.segments();
    if (rubrique === 'admin' || rubrique === 'account' || !suite.length) {
      return '';
    }
    const LIBELLES: Record<string, string> = { new: 'Création', edit: 'Modification', view: 'Fiche', print: 'Impression' };
    return LIBELLES[suite[suite.length - 1]] ?? '';
  });
  readonly lienRubrique = computed(() => `/${this.segmentCourant()}`);

  /**
   * Fil d'Ariane : il se termine par ce qu'on regarde. La clé de traduction est celle du menu,
   * pour que le fil et la navigation disent toujours le même mot.
   */
  readonly filCleTraduction = computed(() => {
    const segment = this.segmentCourant();
    if (!segment) {
      return 'global.menu.home';
    }
    const CLES: Record<string, string> = {
      profil: 'global.menu.entities.profil',
      gestion: 'global.menu.entities.gestion',
      fonction: 'global.menu.entities.fonction',
      region: 'global.menu.entities.region',
      direction: 'global.menu.entities.direction',
      agent: 'global.menu.entities.agent',
      'ayant-droit': 'global.menu.entities.ayantDroit',
      'carte-beneficiaire': 'global.menu.entities.carteBeneficiaire',
      'fins-droit': 'global.menu.entities.finDroit',
      'mon-espace': 'global.menu.entities.monEspace',
      parametre: 'global.menu.entities.parametre',
      'journal-audit': 'global.menu.entities.journalAudit',
      'etablissement-sante': 'global.menu.entities.etablissementSante',
      'demande-prise-en-charge': 'global.menu.entities.demandePriseEnCharge',
      'type-soin': 'global.menu.entities.typeSoin',
      'piece-justificative': 'global.menu.entities.pieceJustificative',
      tache: 'global.menu.entities.tache',
      'boite-reception': 'global.menu.entities.boiteReception',
      notification: 'global.menu.entities.notification',
      'historique-action': 'global.menu.entities.historiqueAction',
      'user-management': 'userManagement.home.title',
      authority: 'global.menu.entities.adminAuthority',
      account: 'global.menu.account.main',
      admin: 'global.menu.admin.main',
    };
    return CLES[segment] ?? 'global.menu.home';
  });

  /** Initiales de l'agent connecté, pour la pastille de l'en-tête. */
  readonly initiales = computed(() => {
    const compte = this.account();
    if (!compte) {
      return '';
    }
    const prenom = compte.firstName?.trim().charAt(0) ?? '';
    const nom = compte.lastName?.trim().charAt(0) ?? '';
    return (prenom + nom || compte.login.slice(0, 2)).toUpperCase();
  });

  constructor() {
    // Les compteurs suivent l'écran : on les relit à chaque navigation, et dès que l'agent
    // est connu. Une valeur périmée vaudrait moins que pas de valeur du tout.
    effect(() => {
      this.account();
      this.segmentCourant();
      this.chargeTravail.rafraichir();
    });

    // Arriver sur un écran du référentiel sans voir où l'on se trouve dans la navigation
    // désoriente : le groupe s'ouvre de lui-même. Il reste refermable à la main.
    effect(() => {
      const segment = this.segmentCourant();
      if (SEGMENTS_REFERENTIEL.includes(segment)) {
        this.referentielCollapsed.set(false);
      }
      if (SEGMENTS_ADMINISTRATION.includes(segment)) {
        this.adminCollapsed.set(false);
      }
      if (SEGMENTS_BENEFICIAIRES.includes(segment)) {
        this.beneficiairesCollapsed.set(false);
      }
    });

    const { VERSION } = environment;
    if (VERSION) {
      this.version = VERSION.toLowerCase().startsWith('v') ? VERSION : `v${VERSION}`;
    } else {
      this.version = '';
    }
  }

  ngOnInit(): void {
    this.profileService.getProfileInfo().subscribe(profileInfo => {
      this.inProduction.set(profileInfo.inProduction ?? true);
      this.openAPIEnabled.set(profileInfo.openAPIEnabled ?? false);
    });
  }

  changeLanguage(languageKey: string): void {
    this.stateStorageService.storeLocale(languageKey);
    this.translateService.use(languageKey);
  }

  collapseNavbar(): void {
    this.isNavbarCollapsed.set(true);
  }

  /** Réduit la navigation à ses icônes, ou la redéploie. */
  basculerRail(): void {
    this.layoutService.basculerRail();
  }

  toggleEntities(): void {
    this.entitiesCollapsed.update(collapsed => !collapsed);
  }

  toggleAdmin(): void {
    this.adminCollapsed.update(collapsed => !collapsed);
  }

  toggleReferentiel(): void {
    this.referentielCollapsed.update(collapsed => !collapsed);
  }

  toggleBeneficiaires(): void {
    this.beneficiairesCollapsed.update(collapsed => !collapsed);
  }

  login(): void {
    this.router.navigate(['/login']);
  }

  logout(): void {
    this.collapseNavbar();
    this.loginService.logout();
    this.router.navigate(['/login']);
  }
}
