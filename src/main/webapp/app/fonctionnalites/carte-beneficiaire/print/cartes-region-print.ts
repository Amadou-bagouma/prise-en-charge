import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { FontAwesomeModule } from '@fortawesome/angular-fontawesome';
import { Subscription } from 'rxjs';

import { AccountService } from 'app/core/auth/account.service';
import { IRegion } from 'app/fonctionnalites/region/region.model';
import { RegionService } from 'app/fonctionnalites/region/service/region.service';
import { AlertError } from 'app/shared/alert';
import { Authority } from 'app/shared/jhipster/constants';
import { TranslateDirective } from 'app/shared/language';
import { ICarteImprimable } from '../carte-beneficiaire.model';
import { CarteBeneficiaireService } from '../service/carte-beneficiaire.service';
import { CarteFaces } from './carte-faces';
import { MENTIONS_VIDES, MentionsCarteService } from './mentions-carte.service';

/**
 * L'impression, en une fois, des cartes de tous les agents et ayants droit d'une région.
 *
 * L'administration choisit la région ; tout autre compte n'a que la sienne, et le serveur y veille.
 */
@Component({
  selector: 'jhi-cartes-region-print',
  templateUrl: './cartes-region-print.html',
  styleUrl: './carte-beneficiaire-print.scss',
  imports: [FormsModule, FontAwesomeModule, AlertError, TranslateDirective, CarteFaces],
})
export class CartesRegionPrint implements OnInit {
  readonly regions = signal<IRegion[]>([]);
  readonly regionId = signal<number | null>(null);
  readonly cartes = signal<ICarteImprimable[]>([]);
  readonly total = signal(0);
  readonly chargement = signal(false);
  /** Vrai quand toutes les cartes sont là : un lot manquant ne doit pas passer inaperçu. */
  readonly complet = signal(false);
  readonly mentions = signal(MENTIONS_VIDES);
  readonly mentionsChargees = signal(false);

  readonly peutImprimer = computed(() => this.complet() && this.mentionsChargees() && this.cartes().length > 0);
  readonly nombreAgents = computed(() => this.cartes().filter(carte => carte.typeBeneficiaire === 'AGENT').length);

  readonly choisitRegion = computed(() => this.accountService.hasAnyAuthority(Authority.ADMIN));
  readonly nomRegion = computed(() => this.accountService.account()?.region?.nom ?? '');

  private readonly accountService = inject(AccountService);
  private readonly regionService = inject(RegionService);
  private readonly carteService = inject(CarteBeneficiaireService);
  private readonly mentionsCarteService = inject(MentionsCarteService);
  private enCours?: Subscription;

  ngOnInit(): void {
    this.mentionsCarteService.charger().subscribe(mentions => {
      this.mentions.set(mentions);
      this.mentionsChargees.set(true);
    });
    if (this.choisitRegion()) {
      this.regionService.query({ size: 1000, sort: ['nom,asc'] }).subscribe(res => this.regions.set(res.body ?? []));
    } else {
      this.charger(null);
    }
  }

  choisirRegion(regionId: number | null): void {
    this.regionId.set(regionId);
    this.enCours?.unsubscribe();
    this.vider();
    if (regionId !== null) {
      this.charger(regionId);
    }
  }

  print(): void {
    if (this.peutImprimer()) {
      globalThis.print();
    }
  }

  previousState(): void {
    globalThis.history.back();
  }

  private vider(): void {
    this.cartes.set([]);
    this.total.set(0);
    this.complet.set(false);
    this.chargement.set(false);
  }

  private charger(regionId: number | null): void {
    this.vider();
    this.chargement.set(true);
    this.enCours = this.carteService.cartesDeLaRegion(regionId).subscribe({
      next: lot => {
        this.total.set(lot.total);
        this.cartes.update(cartes => [...cartes, ...lot.cartes]);
      },
      // Une impression partielle ferait croire que toute la région est servie.
      error: () => this.vider(),
      complete: () => {
        this.chargement.set(false);
        this.complet.set(true);
      },
    });
  }
}
