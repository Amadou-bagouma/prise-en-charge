import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { FontAwesomeModule } from '@fortawesome/angular-fontawesome';
import { NgbInputDatepicker } from '@ng-bootstrap/ng-bootstrap/datepicker';
import { NgbActiveModal } from '@ng-bootstrap/ng-bootstrap/modal';
import dayjs from 'dayjs/esm';

import { DATE_FORMAT } from 'app/config';
import { AlertError } from 'app/shared/alert';
import { TranslateDirective } from 'app/shared/language';

import { DecisionFinDroit } from './fin-droit.service';
import { TypeFinDroit } from './fin-droit.model';

/**
 * Saisie d'une fin de droit : cause, date d'effet, acte, observation.
 *
 * Une date d'effet future programme la fin de droit : elle s'appliquera d'elle-même ce jour-là,
 * et pourra être annulée d'ici là. Une date passée ou du jour l'applique tout de suite.
 */
@Component({
  selector: 'jhi-fin-droit-dialog',
  templateUrl: './fin-droit-dialog.html',
  imports: [FormsModule, FontAwesomeModule, NgbInputDatepicker, AlertError, TranslateDirective],
})
export class FinDroitDialog {
  /** Qui est concerné : « Hadiza SOULEY — matricule 3060 ». */
  intitule = '';

  types: TypeFinDroit[] = [];

  /** Vrai pour un agent : ses ayants droit suivent. */
  repercute = false;

  readonly type = signal('');
  /** Le calendrier du projet travaille en dayjs (voir NgbDateDayjsAdapter). */
  readonly dateEffet = signal<dayjs.Dayjs | null>(dayjs().startOf('day'));
  readonly reference = signal('');
  readonly observation = signal('');
  readonly enCours = signal(false);

  readonly consequence = computed(() => this.types.find(t => t.valeur === this.type())?.consequence ?? '');

  readonly observationObligatoire = computed(() => this.type() === 'AUTRE');

  readonly date = computed(() => {
    const d = this.dateEffet();
    return d && dayjs.isDayjs(d) && d.isValid() ? d : null;
  });

  /** Vrai si la date d'effet est à venir : la fin de droit sera programmée, pas appliquée. */
  readonly programmee = computed(() => !!this.date()?.isAfter(dayjs(), 'day'));

  readonly peutValider = computed(() => !!this.type() && !!this.date() && (!this.observationObligatoire() || !!this.observation().trim()));

  protected readonly activeModal = inject(NgbActiveModal);

  annuler(): void {
    this.activeModal.dismiss();
  }

  valider(): void {
    const date = this.date();
    if (!this.peutValider() || this.enCours() || !date) {
      return;
    }
    this.enCours.set(true);
    this.activeModal.close({
      type: this.type(),
      dateEffet: date.format(DATE_FORMAT),
      reference: this.reference().trim() || null,
      observation: this.observation().trim() || null,
    } satisfies DecisionFinDroit);
  }
}
