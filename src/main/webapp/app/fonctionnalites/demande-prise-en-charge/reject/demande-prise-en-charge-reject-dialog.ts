import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { FontAwesomeModule } from '@fortawesome/angular-fontawesome';
import { NgbActiveModal } from '@ng-bootstrap/ng-bootstrap/modal';

import { AlertError } from 'app/shared/alert';
import { TranslateDirective } from 'app/shared/language';
import { IDemandePriseEnCharge } from '../demande-prise-en-charge.model';
import { DemandePriseEnChargeService } from '../service/demande-prise-en-charge.service';

export const DEMANDE_REJECTED_EVENT = 'demandeRejected';

@Component({
  templateUrl: './demande-prise-en-charge-reject-dialog.html',
  imports: [TranslateDirective, FormsModule, FontAwesomeModule, AlertError],
})
export class DemandePriseEnChargeRejectDialog {
  demandePriseEnCharge?: IDemandePriseEnCharge;
  motif = '';
  readonly isSaving = signal(false);
  readonly tentative = signal(false);
  readonly suggestions = ['Pièce manquante', 'Document illisible', 'Établissement à préciser', 'Bénéficiaire erroné'];

  protected readonly demandePriseEnChargeService = inject(DemandePriseEnChargeService);
  protected readonly activeModal = inject(NgbActiveModal);

  cancel(): void {
    this.activeModal.dismiss();
  }

  /** Le message n'apparaît qu'après une tentative, et disparaît dès que l'on écrit. */
  motifManquant(): boolean {
    return this.tentative() && !this.motif.trim();
  }

  ajouterMotif(suggestion: string): void {
    const deja = this.motif.trim();
    this.motif = deja ? `${deja}\n${suggestion} : ` : `${suggestion} : `;
    document.getElementById('reject-motif')?.focus();
  }

  confirmReject(id: number): void {
    this.tentative.set(true);
    if (!this.motif.trim()) {
      return;
    }
    this.isSaving.set(true);
    this.demandePriseEnChargeService.rejeter(id, this.motif.trim()).subscribe({
      next: () => {
        this.isSaving.set(false);
        this.activeModal.close(DEMANDE_REJECTED_EVENT);
      },
      error: () => this.isSaving.set(false),
    });
  }
}
