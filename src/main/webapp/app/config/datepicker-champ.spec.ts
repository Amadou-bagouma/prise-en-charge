import { Component } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { FormControl, ReactiveFormsModule } from '@angular/forms';

import {
  NgbDateAdapter,
  NgbDateParserFormatter,
  NgbDatepickerI18n,
  NgbInputDatepicker,
  NgbInputDatepickerConfig,
} from '@ng-bootstrap/ng-bootstrap/datepicker';
import dayjs from 'dayjs/esm';
import { beforeEach, describe, expect, it } from 'vitest';

import { NgbDateDayjsAdapter } from './datepicker-adapter';
import { DateFrancaiseParserFormatter, aujourdhui } from './datepicker-format';
import { DatepickerI18n } from './datepicker-i18n';

@Component({
  template: `<input ngbDatepicker #dp="ngbDatepicker" [maxDate]="maxDate" [formControl]="date" />
    <button type="button" (click)="dp.toggle()">Ouvrir</button>`,
  imports: [NgbInputDatepicker, ReactiveFormsModule],
})
class Champ {
  readonly date = new FormControl<dayjs.Dayjs | null>(dayjs('1980-08-05'));
  readonly maxDate = aujourdhui();
}

/** Le champ de date tel que les formulaires l'emploient, avec les fournisseurs de l'application. */
describe('Champ de date', () => {
  let fixture: ComponentFixture<Champ>;
  let champ: HTMLInputElement;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        { provide: NgbDateAdapter, useClass: NgbDateDayjsAdapter },
        { provide: NgbDateParserFormatter, useClass: DateFrancaiseParserFormatter },
        { provide: NgbDatepickerI18n, useClass: DatepickerI18n },
      ],
    });
    const config = TestBed.inject(NgbInputDatepickerConfig);
    config.minDate = { year: 1926, month: 1, day: 1 };
    config.navigation = 'select';
    fixture = TestBed.createComponent(Champ);
    fixture.detectChanges();
    champ = fixture.nativeElement.querySelector('input');
  });

  const saisir = (texte: string): void => {
    champ.value = texte;
    champ.dispatchEvent(new Event('input'));
    champ.dispatchEvent(new Event('change'));
  };

  it('montre la date en jj-mm-aa et rend la bonne date une fois modifiée', () => {
    expect(champ.value).toBe('05-08-80');

    saisir('6/9/1981');

    expect(champ.value).toBe('06-09-81');
    expect(fixture.componentInstance.date.value?.format('YYYY-MM-DD')).toBe('1981-09-06');
    expect(fixture.componentInstance.date.valid).toBe(true);
  });

  it('refuse une naissance que deux chiffres placeraient dans le futur', () => {
    const futur = String((new Date().getFullYear() + 1) % 100).padStart(2, '0');
    saisir(`01-01-${futur}`);

    expect(fixture.componentInstance.date.hasError('ngbDate')).toBe(true);
  });

  it('ouvre un calendrier en français, semaine commençant le lundi', async () => {
    fixture.nativeElement.querySelector('button').click();
    fixture.detectChanges();
    await fixture.whenStable();

    const calendrier: HTMLElement = fixture.nativeElement.querySelector('ngb-datepicker');
    const mois = [...calendrier.querySelectorAll('select')[0].options].map(option => option.getAttribute('aria-label'));
    expect(mois).toContain('Août');
    const jours = [...calendrier.querySelectorAll('.ngb-dp-weekday')].map(jour => jour.textContent.trim());
    expect(jours.join('')).toBe('LMMJVSD');
  });
});
