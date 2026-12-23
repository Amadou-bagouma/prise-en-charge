import { NgClass } from '@angular/common';
import { Component, computed, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { FontAwesomeModule } from '@fortawesome/angular-fontawesome';

import { LienPermisPipe } from 'app/shared/auth';
import { Alert, AlertError } from 'app/shared/alert';
import { AccountService } from 'app/core/auth/account.service';
import { ConfirmService } from 'app/shared/confirm';
import { FormatMediumDatePipe } from 'app/shared/date';
import { TranslateDirective } from 'app/shared/language';
import { Action } from 'app/shared/jhipster/actions.constants';
import { Authority } from 'app/shared/jhipster/constants';
import { ICarteBeneficiaire } from '../carte-beneficiaire.model';
import { CarteBeneficiaireService } from '../service/carte-beneficiaire.service';
import { etatValidite, libelleValidite, tonValidite } from '../validite';

@Component({
  selector: 'jhi-carte-beneficiaire-detail',
  templateUrl: './carte-beneficiaire-detail.html',
  imports: [LienPermisPipe, NgClass, FontAwesomeModule, Alert, AlertError, TranslateDirective, RouterLink, FormatMediumDatePipe],
})
export class CarteBeneficiaireDetail {
  readonly carteBeneficiaire = input<ICarteBeneficiaire | null>(null);
  readonly carteModifiee = signal<ICarteBeneficiaire | null>(null);
  readonly carteAffichee = computed(() => this.carteModifiee() ?? this.carteBeneficiaire());

  protected readonly accountService = inject(AccountService);
  protected readonly confirmService = inject(ConfirmService);
  protected readonly carteService = inject(CarteBeneficiaireService);

  readonly peutValider = computed(() => {
    const statut = this.carteAffichee()?.statutValidation;
    return (
      (statut === 'EN_ATTENTE_VALIDATION_DRH_1' && this.accountService.hasAnyAuthority(Action.CARTE_VALIDER_DRH_1)) ||
      (statut === 'EN_ATTENTE_VALIDATION_DRH_2' && this.accountService.hasAnyAuthority(Action.CARTE_VALIDER_DRH_2))
    );
  });

  readonly peutImprimer = computed(
    () =>
      this.carteAffichee()?.statutValidation === 'VALIDEE' && this.accountService.hasAnyAuthority([Action.CARTE_IMPRIMER, Authority.ADMIN]),
  );
  readonly peutModifier = computed(
    () =>
      this.carteAffichee()?.statutValidation !== 'VALIDEE' && this.accountService.hasAnyAuthority([Action.CARTE_MODIFIER, Authority.ADMIN]),
  );

  libelleValidation(carte: ICarteBeneficiaire): string {
    switch (carte.statutValidation) {
      case 'EN_ATTENTE_VALIDATION_DRH_1':
        return 'En attente du premier visa DRH';
      case 'EN_ATTENTE_VALIDATION_DRH_2':
        return 'En attente du second visa DRH';
      case 'VALIDEE':
        return 'Validée';
      default:
        return 'Statut de validation inconnu';
    }
  }

  valider(): void {
    const carte = this.carteAffichee();
    if (!carte?.id || !this.peutValider()) {
      return;
    }
    const premierVisa = carte.statutValidation === 'EN_ATTENTE_VALIDATION_DRH_1';
    this.confirmService
      .confirmer({
        titre: premierVisa ? 'Confirmer le premier visa DRH' : 'Confirmer le second visa DRH',
        message: `La carte ${carte.numeroCarte} passera à l'étape suivante du circuit de validation.`,
        libelleConfirmer: 'Valider cette étape',
      })
      .subscribe(() => this.carteService.valider(carte.id).subscribe(miseAJour => this.carteModifiee.set(miseAJour)));
  }

  /** Le mot qui dit si la carte est utilisable aujourd'hui. */
  libelleValidite = libelleValidite;

  /** Le ton correspondant, du système de design. */
  tonValidite = tonValidite;

  /**
   * L'état de validité, pour dire quoi faire plutôt que de laisser l'agent le déduire.
   *
   * Une carte expirée présentée au prestataire est refusée sur place : autant l'écrire sur la
   * fiche, à côté des dates, plutôt que de compter sur la comparaison mentale de deux dates.
   */
  etat = etatValidite;

  /** Les deux visas, puis la carte validée : où elle en est se voit d'un coup d'œil. */
  readonly etapes = computed(() => {
    const rang = { EN_ATTENTE_VALIDATION_DRH_1: 0, EN_ATTENTE_VALIDATION_DRH_2: 1, VALIDEE: 3 }[
      this.carteAffichee()?.statutValidation ?? 'EN_ATTENTE_VALIDATION_DRH_1'
    ];
    return ['Premier visa DRH', 'Second visa DRH', 'Carte validée'].map((libelle, i) => ({ libelle, faite: i < rang, active: i === rang }));
  });

  previousState(): void {
    globalThis.history.back();
  }
}
