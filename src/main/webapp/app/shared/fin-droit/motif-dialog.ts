import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { FontAwesomeModule } from '@fortawesome/angular-fontawesome';
import { NgbActiveModal } from '@ng-bootstrap/ng-bootstrap/modal';

/** Confirmation d'un geste qui rend le droit (réintégration) ou retire une décision (annulation). */
@Component({
  selector: 'jhi-motif-dialog',
  template: `
    <form name="motifForm" novalidate (ngSubmit)="valider()">
      <div class="modal-header">
        <div>
          <h2 class="modal-title" data-cy="motifHeading">{{ titre }}</h2>
          <p class="pec-titre-ecran__aide">{{ intitule }}</p>
        </div>
        <button type="button" class="btn-close" aria-label="Fermer" (click)="annuler()"></button>
      </div>
      <div class="modal-body">
        @if (explication) {
          <div class="pec-alerte pec-alerte--info mb-3">
            <fa-icon class="pec-alerte__ico" icon="info-circle" />
            <span class="pec-alerte__txt" data-cy="motifExplication">{{ explication }}</span>
          </div>
        }
        <div class="pec-champ">
          <label class="pec-champ__lib" for="motif_texte">Motif (facultatif)</label>
          <textarea
            class="pec-champ__ctrl"
            id="motif_texte"
            name="motif"
            rows="3"
            maxlength="450"
            aria-describedby="motif_aide"
            data-cy="motifTexte"
            [ngModel]="motif()"
            (ngModelChange)="motif.set($event)"
          ></textarea>
          <span id="motif_aide" class="pec-champ__aide">Conservé dans l'historique de la fin de droit.</span>
        </div>
      </div>
      <div class="modal-footer">
        <button type="button" class="pec-btn pec-btn--secondaire" (click)="annuler()" data-cy="motifAnnuler">
          <span>Retour</span>
        </button>
        <button type="submit" class="pec-btn pec-btn--primaire" data-cy="motifValider">{{ action }}</button>
      </div>
    </form>
  `,
  imports: [FormsModule, FontAwesomeModule],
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
