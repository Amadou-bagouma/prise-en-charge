import { Component } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';

import { FaIconLibrary } from '@fortawesome/angular-fontawesome';
import { NgbDateAdapter, NgbDateParserFormatter, NgbDatepickerI18n } from '@ng-bootstrap/ng-bootstrap/datepicker';
import { provideTranslateService } from '@ngx-translate/core';
import { beforeEach, describe, expect, it } from 'vitest';

import { NgbDateDayjsAdapter } from 'app/config/datepicker-adapter';
import { DateFrancaiseParserFormatter } from 'app/config/datepicker-format';
import { DatepickerI18n } from 'app/config/datepicker-i18n';
import { fontAwesomeIcons } from 'app/config/font-awesome-icons';

import { ChampDateHeure } from './champ-date-heure';
import { focaliserPremierChampEnErreur } from './champ-en-erreur';

@Component({
  template: `<form [formGroup]="form">
    <label for="field_debut">Début</label>
    <jhi-champ-date-heure nom="debut" formControlName="debut" obligatoire [erreur]="form.controls.debut.invalid" />
  </form>`,
  imports: [ReactiveFormsModule, ChampDateHeure],
})
class Ecran {
  readonly form = new FormGroup({
    debut: new FormControl<string | null>('2026-03-05T14:30', { validators: [Validators.required] }),
  });
}

describe('Champ date et heure', () => {
  let fixture: ComponentFixture<Ecran>;
  let date: HTMLInputElement;
  let heure: HTMLInputElement;

  beforeEach(async () => {
    TestBed.configureTestingModule({
      providers: [
        provideTranslateService(),
        { provide: NgbDateAdapter, useClass: NgbDateDayjsAdapter },
        { provide: NgbDateParserFormatter, useClass: DateFrancaiseParserFormatter },
        { provide: NgbDatepickerI18n, useClass: DatepickerI18n },
      ],
    });
    TestBed.inject(FaIconLibrary).addIcons(...fontAwesomeIcons);
    fixture = TestBed.createComponent(Ecran);
    fixture.detectChanges();
    await fixture.whenStable();
    [date, heure] = fixture.nativeElement.querySelectorAll('input');
  });

  const saisir = async (champ: HTMLInputElement, texte: string): Promise<void> => {
    champ.value = texte;
    for (const evenement of ['input', 'change', 'blur']) {
      champ.dispatchEvent(new Event(evenement));
    }
    fixture.detectChanges();
    await fixture.whenStable();
  };
  const controle = (): FormControl<string | null> => fixture.componentInstance.form.controls.debut;

  it('montre la date en jj-mm-aa et l’heure sur 24 heures, sans toucher à la valeur', () => {
    expect(date.value).toBe('05-03-26');
    expect(heure.value).toBe('14:30');
    expect(date.id).toBe('field_debut');
    expect(controle().value).toBe('2026-03-05T14:30');
    expect(controle().dirty).toBe(false);
  });

  it('rend la valeur attendue par les formulaires', async () => {
    await saisir(date, '6/4/26');
    await saisir(heure, '9h05');

    expect(heure.value).toBe('09:05');
    expect(controle().value).toBe('2026-04-06T09:05');
    expect(controle().valid).toBe(true);
    expect(controle().touched).toBe(true);
  });

  it('refuse une heure impossible ou absente et le dit', async () => {
    for (const texte of ['25:00', '12:75', 'midi', '']) {
      await saisir(heure, texte);
      expect(controle().hasError('dateHeure')).toBe(true);
      expect(fixture.nativeElement.querySelector('#erreur_debut').textContent).toContain('dateHeureInvalide');
    }
  });

  it('refuse une date illisible', async () => {
    await saisir(date, '31-02-26');
    expect(controle().hasError('dateHeure')).toBe(true);
  });

  it('entièrement vidé, n’est refusé que s’il est obligatoire', async () => {
    await saisir(date, '');
    await saisir(heure, '');

    expect(controle().value).toBeNull();
    expect(controle().errors).toEqual({ required: true });
    controle().removeValidators(Validators.required);
    controle().updateValueAndValidity();
    expect(controle().valid).toBe(true);
  });

  it('se désactive et se réactive en entier', () => {
    controle().disable();
    fixture.detectChanges();
    expect([date.disabled, heure.disabled]).toEqual([true, true]);
    controle().enable();
    fixture.detectChanges();
    expect([date.disabled, heure.disabled]).toEqual([false, false]);
  });

  it('reçoit le focus quand il est le premier champ en erreur', async () => {
    document.body.appendChild(fixture.nativeElement);
    await saisir(heure, '');
    focaliserPremierChampEnErreur(fixture.nativeElement);
    expect(document.activeElement).toBe(date);
  });
});
