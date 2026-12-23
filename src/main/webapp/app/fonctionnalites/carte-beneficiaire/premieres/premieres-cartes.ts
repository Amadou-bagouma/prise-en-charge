import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { FontAwesomeModule } from '@fortawesome/angular-fontawesome';
import { Subscription } from 'rxjs';

import { AccountService } from 'app/core/auth/account.service';
import { IRegion } from 'app/fonctionnalites/region/region.model';
import { RegionService } from 'app/fonctionnalites/region/service/region.service';
import { AlertError } from 'app/shared/alert';
import { ConfirmService } from 'app/shared/confirm/confirm.service';
import { Authority } from 'app/shared/jhipster/constants';
import { IPremieresCartes, IRefusCarte } from '../carte-beneficiaire.model';
import { CarteBeneficiaireService } from '../service/carte-beneficiaire.service';
import { RefusCartes } from '../refus-cartes';

/**
 * L'établissement, en une fois, de la première carte des agents et ayants droit d'une région.
 *
 * L'écran annonce d'abord ce qui sera établi. Les cartes suivent ensuite le circuit ordinaire :
 * deux visas DRH, puis l'impression.
 */
@Component({
  selector: 'jhi-premieres-cartes',
  templateUrl: './premieres-cartes.html',
  imports: [FormsModule, RouterLink, FontAwesomeModule, AlertError, RefusCartes],
})
export class PremieresCartes implements OnInit {
  readonly regions = signal<IRegion[]>([]);
  readonly regionId = signal<number | null>(null);
  readonly apercu = signal<IPremieresCartes | null>(null);
  readonly chargement = signal(false);

  readonly enCours = signal(false);
  readonly termine = signal(false);
  /** Vrai si un lot a échoué : les cartes déjà établies le restent, il suffit de reprendre. */
  readonly interrompu = signal(false);
  readonly etablies = signal(0);
  readonly prevues = signal(0);
  readonly refus = signal<IRefusCarte[]>([]);

  readonly sansCarte = computed(() => (this.apercu()?.agents ?? 0) + (this.apercu()?.ayantsDroit ?? 0));
  /** Un titulaire qui vient d'être refusé le serait encore : il ne compte plus parmi les cartes à établir. */
  readonly aEtablir = computed(() => Math.max(0, this.sansCarte() - this.refus().length));
  readonly peutEtablir = computed(() => !this.chargement() && !this.enCours() && this.aEtablir() > 0);

  readonly choisitRegion = computed(() => this.accountService.hasAnyAuthority(Authority.ADMIN));
  readonly nomRegion = computed(() =>
    this.choisitRegion()
      ? (this.regions().find(region => region.id === this.regionId())?.nom ?? '')
      : (this.accountService.account()?.region?.nom ?? ''),
  );

  private readonly accountService = inject(AccountService);
  private readonly regionService = inject(RegionService);
  private readonly carteService = inject(CarteBeneficiaireService);
  private readonly confirmService = inject(ConfirmService);
  private lecture?: Subscription;

  ngOnInit(): void {
    if (this.choisitRegion()) {
      this.regionService.query({ size: 1000, sort: ['nom,asc'] }).subscribe(res => this.regions.set(res.body ?? []));
    } else {
      this.chargerApercu();
    }
  }

  choisirRegion(regionId: number | null): void {
    this.regionId.set(regionId);
    this.oublierResultat();
    this.lecture?.unsubscribe();
    this.chargement.set(false);
    this.apercu.set(null);
    if (regionId !== null) {
      this.chargerApercu();
    }
  }

  etablir(): void {
    if (!this.peutEtablir()) {
      return;
    }
    const nombre = this.aEtablir();
    this.confirmService
      .confirmer({
        titre: 'Établir les premières cartes',
        message: `${nombre} carte${nombre > 1 ? 's' : ''} à établir pour la région ${this.nomRegion()}. Chacune devra recevoir les deux visas DRH avant d'être imprimée.`,
        libelleConfirmer: 'Établir les cartes',
      })
      .subscribe(() => this.lancer());
  }

  private lancer(): void {
    this.oublierResultat();
    this.prevues.set(this.sansCarte());
    this.enCours.set(true);
    this.carteService.etablirPremieresCartes(this.regionId()).subscribe({
      next: lot => {
        this.etablies.update(total => total + lot.traitees);
        this.refus.update(refus => [...refus, ...lot.refus]);
      },
      error: () => {
        this.interrompu.set(true);
        this.finir();
      },
      complete: () => {
        this.termine.set(true);
        this.finir();
      },
    });
  }

  private finir(): void {
    this.enCours.set(false);
    this.chargerApercu();
  }

  private oublierResultat(): void {
    this.termine.set(false);
    this.interrompu.set(false);
    this.etablies.set(0);
    this.refus.set([]);
  }

  private chargerApercu(): void {
    this.chargement.set(true);
    this.lecture = this.carteService.apercuPremieresCartes(this.regionId()).subscribe({
      next: apercu => {
        this.apercu.set(apercu);
        this.chargement.set(false);
      },
      error: () => {
        this.apercu.set(null);
        this.chargement.set(false);
      },
    });
  }
}
