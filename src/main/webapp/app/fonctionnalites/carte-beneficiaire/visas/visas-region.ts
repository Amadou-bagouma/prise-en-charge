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
import { ICartesAViser, IRefusCarte } from '../carte-beneficiaire.model';
import { RefusCartes } from '../refus-cartes';
import { CarteBeneficiaireService } from '../service/carte-beneficiaire.service';

/** Ce qu'a donné un visa groupé, terminé ou non. */
interface BilanVisa {
  etape: ICartesAViser['etape'];
  prevues: number;
  visees: number;
  refus: IRefusCarte[];
  etat: 'EN_COURS' | 'TERMINE' | 'INTERROMPU';
}

/**
 * Le visa DRH donné, en une fois, à toutes les cartes d'une région qui l'attendent.
 *
 * Les deux visas restent deux gestes : chacun a son bouton, et le serveur ne propose que ceux du
 * ressort du compte connecté.
 */
@Component({
  selector: 'jhi-visas-region',
  templateUrl: './visas-region.html',
  imports: [FormsModule, RouterLink, FontAwesomeModule, AlertError, RefusCartes],
})
export class VisasRegion implements OnInit {
  readonly regions = signal<IRegion[]>([]);
  readonly regionId = signal<number | null>(null);
  readonly etapes = signal<ICartesAViser[] | null>(null);
  readonly chargement = signal(false);
  readonly bilan = signal<BilanVisa | null>(null);

  readonly enCours = computed(() => this.bilan()?.etat === 'EN_COURS');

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
      this.charger();
    }
  }

  choisirRegion(regionId: number | null): void {
    this.regionId.set(regionId);
    this.bilan.set(null);
    this.lecture?.unsubscribe();
    this.chargement.set(false);
    this.etapes.set(null);
    if (regionId !== null) {
      this.charger();
    }
  }

  nomVisa(etape: ICartesAViser['etape']): string {
    return etape === 'EN_ATTENTE_VALIDATION_DRH_1' ? 'premier visa' : 'second visa';
  }

  /** Une carte qui vient d'être refusée le serait encore : elle ne compte plus parmi les cartes à viser. */
  aViser(cartes: ICartesAViser): number {
    const bilan = this.bilan();
    return Math.max(0, cartes.nombre - (bilan?.etape === cartes.etape ? bilan.refus.length : 0));
  }

  /** La liste des cartes concernées, à parcourir avant de viser. */
  filtreListe(cartes: ICartesAViser): Record<string, string | number> {
    const regionId = this.regionId();
    return { statutValidation: cartes.etape, ...(regionId === null ? {} : { 'filter[regionId.equals]': regionId }) };
  }

  viser(cartes: ICartesAViser): void {
    const nombre = this.aViser(cartes);
    const { derniere, etape } = cartes;
    if (this.enCours() || this.chargement() || nombre === 0 || derniere === null) {
      return;
    }
    const suite =
      etape === 'EN_ATTENTE_VALIDATION_DRH_1' ? 'Elles attendront ensuite le second visa.' : 'Elles pourront ensuite être imprimées.';
    this.confirmService
      .confirmer({
        titre: `Donner le ${this.nomVisa(etape)}`,
        message: `Vous donnez le ${this.nomVisa(etape)} DRH à ${nombre} carte${nombre > 1 ? 's' : ''} de la région ${this.nomRegion()}. ${suite} Un visa ne se retire pas.`,
        libelleConfirmer: `Donner le ${this.nomVisa(etape)}`,
      })
      .subscribe(() => this.lancer(etape, derniere, cartes.nombre));
  }

  private lancer(etape: ICartesAViser['etape'], derniere: number, prevues: number): void {
    this.bilan.set({ etape, prevues, visees: 0, refus: [], etat: 'EN_COURS' });
    this.carteService.viserCartes(this.regionId(), etape, derniere).subscribe({
      next: lot =>
        this.bilan.update(bilan => bilan && { ...bilan, visees: bilan.visees + lot.traitees, refus: [...bilan.refus, ...lot.refus] }),
      error: () => this.finir('INTERROMPU'),
      complete: () => this.finir('TERMINE'),
    });
  }

  private finir(etat: BilanVisa['etat']): void {
    this.bilan.update(bilan => bilan && { ...bilan, etat });
    this.charger();
  }

  private charger(): void {
    this.chargement.set(true);
    this.lecture = this.carteService.cartesAViser(this.regionId()).subscribe({
      next: etapes => {
        this.etapes.set(etapes);
        this.chargement.set(false);
      },
      error: () => {
        this.etapes.set(null);
        this.chargement.set(false);
      },
    });
  }
}
