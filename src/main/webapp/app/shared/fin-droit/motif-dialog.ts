import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { FontAwesomeModule } from '@fortawesome/angular-fontawesome';
import { NgbActiveModal } from '@ng-bootstrap/ng-bootstrap/modal';

import { TranslateDirective } from 'app/shared/language';

/** Confirmation d'un geste qui rend le droit (réintégration) ou retire une décision (annulation). */
@Component({
  selector: 'jhi-motif-dialog',
  template: `
    <form name="motifForm" novalidate (ngSubmit)="valider()">
      <div class="modal-header">
        <h2 class="modal-title" data-cy="motifHeading">{{ titre }}</h2>
        <button type="button" class="btn-close" aria-label="Fermer" (click)="annuler()"></button>
      </div>
      <div class="modal-body">
        <p class="pec-muted">
          <strong>{{ intitule }}</strong>
        </p>
        @if (explication) {
          <p class="pec-muted" data-cy="motifExplication">{{ explication }}</p>
        }
        <div class="jhi-field">
          <label class="form-label" for="motif_texte">Motif / observation</label>
          <textarea
            class="form-control"
            id="motif_texte"
            name="motif"
            rows="3"
            maxlength="450"
            data-cy="motifTexte"
            [ngModel]="motif()"
            (ngModelChange)="motif.set($event)"
          ></textarea>
        </div>
      </div>
      <div class="modal-footer">
        <button type="button" class="btn btn-secondary" (click)="annuler()" data-cy="motifAnnuler">
          <fa-icon icon="ban" />&nbsp;<span jhiTranslate="entity.action.cancel">Annuler</span>
        </button>
        <button type="submit" class="btn btn-accent" data-cy="motifValider"><fa-icon icon="check" />&nbsp;{{ action }}</button>
      </div>
    </form>
  `,
  imports: [FormsModule, FontAwesomeModule, TranslateDirective],
})
export class MotifDialog {
  titre = '';
  intitule = '';
  explication = '';
  action = 'Confirmer';

  readonly motif = signal('');

  protected readonly activeModal = inject(NgbActiveModal);

  annuler(): void {
    this.activeModal.dismiss();
  }

  valider(): void {
    this.activeModal.close(this.motif().trim());
  }
}
