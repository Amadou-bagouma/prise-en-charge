import { Component, booleanAttribute, computed, forwardRef, input, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import {
  ControlValueAccessor,
  FormControl,
  NG_VALIDATORS,
  NG_VALUE_ACCESSOR,
  ReactiveFormsModule,
  ValidationErrors,
  Validator,
} from '@angular/forms';

import { FontAwesomeModule } from '@fortawesome/angular-fontawesome';
import { NgbInputDatepicker } from '@ng-bootstrap/ng-bootstrap/datepicker';
import { TranslatePipe } from '@ngx-translate/core';
import dayjs from 'dayjs/esm';
import { merge } from 'rxjs';

import { DATE_FORMAT } from 'app/config/input.constants';
import { TranslateDirective } from 'app/shared/language';

/**
 * Date et heure : le calendrier français de l'application, suivi de l'heure sur 24 heures.
 *
 * Il remplace `datetime-local`, dont le format et la langue sont ceux du navigateur. Sa valeur
 * est la même (aaaa-mm-jjThh:mm) : les services de formulaire n'ont pas à le savoir.
 */
@Component({
  selector: 'jhi-champ-date-heure',
  templateUrl: './champ-date-heure.html',
  imports: [ReactiveFormsModule, NgbInputDatepicker, FontAwesomeModule, TranslatePipe, TranslateDirective],
  providers: [
    { provide: NG_VALUE_ACCESSOR, useExisting: forwardRef(() => ChampDateHeure), multi: true },
    { provide: NG_VALIDATORS, useExisting: forwardRef(() => ChampDateHeure), multi: true },
  ],
})
export class ChampDateHeure implements ControlValueAccessor, Validator {
  /** Nom du champ : l'identifiant attendu par le libellé en découle (`field_` suivi du nom). */
  readonly nom = input.required<string>();
  readonly obligatoire = input(false, { transform: booleanAttribute });
  /** Vrai quand l'écran juge le moment venu de montrer l'erreur. */
  readonly erreur = input(false);

  protected readonly date = new FormControl<dayjs.Dayjs | null>(null);
  protected readonly heure = new FormControl('', { nonNullable: true });
  /** Une partie manque ou ne se lit pas : ce n'est ni un champ vide, ni une date. */
  protected readonly incomplet = signal(false);
  protected readonly idErreur = computed(() => (this.erreur() ? `erreur_${this.nom()}` : null));

  private onChange?: (valeur: string | null) => void;
  private onTouched?: () => void;

  constructor() {
    merge(this.date.valueChanges, this.heure.valueChanges)
      .pipe(takeUntilDestroyed())
      .subscribe(() => this.transmettre());
  }

  writeValue(valeur: string | null | undefined): void {
    const date = valeur ? dayjs(valeur) : null;
    const lisible = date?.isValid() ? date : null;
    this.incomplet.set(false);
    this.date.setValue(lisible, { emitEvent: false });
    this.heure.setValue(lisible?.format('HH:mm') ?? '', { emitEvent: false });
  }

  registerOnChange(fn: (valeur: string | null) => void): void {
    this.onChange = fn;
  }

  registerOnTouched(fn: () => void): void {
    this.onTouched = fn;
  }

  setDisabledState(desactive: boolean): void {
    for (const champ of [this.date, this.heure]) {
      if (desactive) {
        champ.disable({ emitEvent: false });
      } else {
        champ.enable({ emitEvent: false });
      }
    }
  }

  validate(): ValidationErrors | null {
    return this.incomplet() ? { dateHeure: true } : null;
  }

  protected quitter(): void {
    const heure = lireHeure(this.heure.value);
    if (heure) {
      this.heure.setValue(heure, { emitEvent: false });
    }
    this.onTouched?.();
  }

  private transmettre(): void {
    const date = this.date.valid ? this.date.value : null;
    const heure = lireHeure(this.heure.value);
    const vide = !this.date.value && !this.heure.value.trim();
    this.incomplet.set(!vide && !(date && heure));
    this.onChange?.(date && heure ? `${date.format(DATE_FORMAT)}T${heure}` : null);
  }
}

/** « 9:05 », « 9h05 », « 0905 » ou « 9h » : l'heure sur 24 heures, ou rien si elle ne se lit pas. */
function lireHeure(texte: string): string | null {
  const parties = /^(\d{1,2})(?:[:hH.]?(\d{2})|[hH])?$/.exec(texte.trim());
  if (!parties) {
    return null;
  }
  const heures = Number(parties[1]);
  const minutes = Number(parties.at(2) ?? 0);
  return heures < 24 && minutes < 60 ? `${String(heures).padStart(2, '0')}:${String(minutes).padStart(2, '0')}` : null;
}
