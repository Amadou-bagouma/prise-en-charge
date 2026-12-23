import { HttpResponse } from '@angular/common/http';
import { NgClass, NgTemplateOutlet } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';

import { FontAwesomeModule } from '@fortawesome/angular-fontawesome';
import { Subscription } from 'rxjs';

import { AccountService } from 'app/core/auth';
import { FormatMediumDatePipe, FormatMediumDatetimePipe } from 'app/shared/date';
import {
  EtatFinDroit,
  IFinDroit,
  joursAvantEffet,
  libelleEcheance,
  libelleEtatFinDroit,
  nomConcerne,
  tonEtatFinDroit,
} from 'app/shared/fin-droit/fin-droit.model';
import { FinDroitService } from 'app/shared/fin-droit/fin-droit.service';
import { Action } from 'app/shared/jhipster/actions.constants';
import { Authority } from 'app/shared/jhipster/constants';
import { Squelette } from 'app/shared/squelette';

type Onglet = 'A_VENIR' | 'HISTORIQUE';
type Nature = 'TOUTES' | 'DECIDEES' | 'AUTOMATIQUES';

const HORIZONS = [
  { jours: 30, libelle: '30 jours' },
  { jours: 90, libelle: '3 mois' },
  { jours: 180, libelle: '6 mois' },
  { jours: 365, libelle: '1 an' },
];

const ETATS: { valeur: EtatFinDroit | ''; libelle: string }[] = [
  { valeur: 'APPLIQUEE', libelle: 'Appliquées' },
  { valeur: 'PROGRAMMEE', libelle: 'Programmées' },
  { valeur: 'LEVEE', libelle: 'Levées' },
  { valeur: 'ANNULEE', libelle: 'Annulées' },
  { valeur: '', libelle: 'Toutes' },
];

/** En deçà, une échéance est signalée : il reste peu de temps pour l'annuler ou prévenir. */
const JOURS_PROCHES = 7;

/** Sans accents ni casse : « aichatou » retrouve « Aïchatou ». */
const normaliser = (texte: string): string =>
  texte
    .normalize('NFD')
    .replace(/\p{Diacritic}/gu, '')
    .toLowerCase();

/**
 * Suivi des fins de droit : ce qui arrive (retraites programmées, enfants qui atteignent l'âge
 * limite) et ce qui a été décidé.
 */
@Component({
  selector: 'jhi-fins-droit',
  templateUrl: './fins-droit.html',
  styleUrl: './fins-droit.scss',
  imports: [Squelette, NgClass, NgTemplateOutlet, RouterLink, FontAwesomeModule, FormatMediumDatePipe, FormatMediumDatetimePipe],
})
export class FinsDroit {
  readonly onglet = signal<Onglet>('A_VENIR');

  readonly jours = signal(90);
  readonly aVenir = signal<IFinDroit[]>([]);
  readonly nature = signal<Nature>('TOUTES');
  readonly recherche = signal('');

  readonly etat = signal<EtatFinDroit | ''>('APPLIQUEE');
  readonly historique = signal<IFinDroit[]>([]);
  readonly page = signal(0);
  readonly total = signal(0);
  readonly taille = 20;

  readonly chargement = signal(false);
  /** Un échec se dit : une liste vide laisserait croire qu'aucun droit ne prend fin. */
  readonly echec = signal(false);

  readonly horizons = HORIZONS;
  readonly etats = ETATS;

  /** Une décision porte un identifiant ; une limite d'âge n'est qu'une prévision, calculée. */
  readonly natures = computed<{ valeur: Nature; libelle: string; nombre: number }[]>(() => {
    const decidees = this.aVenir().filter(f => f.id !== null).length;
    return [
      { valeur: 'TOUTES', libelle: 'Toutes', nombre: this.aVenir().length },
      { valeur: 'DECIDEES', libelle: 'Décisions programmées', nombre: decidees },
      { valeur: 'AUTOMATIQUES', libelle: 'Limites d’âge', nombre: this.aVenir().length - decidees },
    ];
  });

  readonly aVenirFiltrees = computed(() => {
    const nature = this.nature();
    const terme = normaliser(this.recherche().trim());
    return this.aVenir().filter(
      f =>
        (nature === 'TOUTES' || (nature === 'DECIDEES') === (f.id !== null)) &&
        normaliser([f.agentMatricule, f.agentNom, f.agentPrenom, f.ayantDroitNom, f.ayantDroitPrenom, f.reference].join(' ')).includes(
          terme,
        ),
    );
  });

  readonly imminentes = computed(() => this.aVenir().filter(f => this.estProche(f)).length);

  readonly premier = computed(() => this.page() * this.taille + 1);
  readonly dernier = computed(() => Math.min((this.page() + 1) * this.taille, this.total()));
  readonly dernierePage = computed(() => (this.page() + 1) * this.taille >= this.total());

  libelleEtat = libelleEtatFinDroit;
  tonEtat = tonEtatFinDroit;
  libelleEcheance = libelleEcheance;
  concerne = nomConcerne;

  private readonly accountService = inject(AccountService);
  // Les noms ne mènent à la fiche que si le compte peut l'ouvrir.
  // eslint-disable-next-line @typescript-eslint/member-ordering
  readonly ouvreAgents = computed(() => this.accountService.hasAnyAuthority([Action.AGENT_CONSULTER, Authority.ADMIN]));
  // eslint-disable-next-line @typescript-eslint/member-ordering
  readonly ouvreAyantsDroit = computed(() => this.accountService.hasAnyAuthority([Action.AYANT_DROIT_CONSULTER, Authority.ADMIN]));

  private readonly finDroitService = inject(FinDroitService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private appel?: Subscription;

  constructor() {
    // Les filtres vivent dans l'adresse : revenir d'une fiche rend la liste telle qu'on l'a quittée.
    const parametres = this.route.snapshot.queryParamMap;
    const jours = Number(parametres.get('jours'));
    if (HORIZONS.some(h => h.jours === jours)) {
      this.jours.set(jours);
    }
    const etat = ETATS.find(e => e.valeur === parametres.get('etat'));
    if (etat) {
      this.etat.set(etat.valeur);
    }
    if (parametres.get('onglet') === 'decisions') {
      this.onglet.set('HISTORIQUE');
    }
    this.recharger();
  }

  choisirOnglet(onglet: Onglet): void {
    if (onglet === this.onglet()) {
      return;
    }
    this.onglet.set(onglet);
    this.appliquer();
  }

  changerHorizon(jours: number): void {
    this.jours.set(jours);
    this.appliquer();
  }

  changerEtat(etat: EtatFinDroit | ''): void {
    this.etat.set(etat);
    this.appliquer();
  }

  recharger(): void {
    if (this.onglet() === 'A_VENIR') {
      this.chargerAVenir();
    } else {
      this.chargerHistorique(this.page());
    }
  }

  chargerHistorique(page: number): void {
    this.demarrer();
    this.appel = this.finDroitService.lister(this.etat() || null, page, this.taille).subscribe({
      next: (res: HttpResponse<IFinDroit[]>) => {
        this.historique.set(res.body ?? []);
        this.total.set(Number(res.headers.get('X-Total-Count') ?? 0));
        this.page.set(page);
        this.chargement.set(false);
      },
      error: () => this.echouer(),
    });
  }

  effacerFiltres(): void {
    this.recherche.set('');
    this.nature.set('TOUTES');
  }

  estProche(f: IFinDroit): boolean {
    const jours = joursAvantEffet(f);
    return jours !== null && jours <= JOURS_PROCHES;
  }

  private chargerAVenir(): void {
    this.demarrer();
    this.appel = this.finDroitService.aVenir(this.jours()).subscribe({
      next: liste => {
        this.aVenir.set(liste);
        this.chargement.set(false);
      },
      error: () => this.echouer(),
    });
  }

  private appliquer(): void {
    this.page.set(0);
    this.router.navigate([], {
      relativeTo: this.route,
      replaceUrl: true,
      queryParams: this.onglet() === 'A_VENIR' ? { jours: this.jours() } : { onglet: 'decisions', etat: this.etat() },
    });
    this.recharger();
  }

  private demarrer(): void {
    // Changer vite de période ne doit pas laisser la réponse la plus lente l'emporter.
    this.appel?.unsubscribe();
    this.echec.set(false);
    this.chargement.set(true);
  }

  private echouer(): void {
    this.chargement.set(false);
    this.echec.set(true);
  }
}
