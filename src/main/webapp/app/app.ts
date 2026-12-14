import { registerLocaleData } from '@angular/common';
import locale from '@angular/common/locales/en';
import { Component, inject } from '@angular/core';

import { FaIconLibrary } from '@fortawesome/angular-fontawesome';
import { NgbDatepickerConfig, NgbInputDatepickerConfig } from '@ng-bootstrap/ng-bootstrap/datepicker';
import dayjs from 'dayjs/esm';

import { fontAwesomeIcons } from './config/font-awesome-icons';
import Main from './layouts/main/main';

@Component({
  selector: 'jhi-app',
  template: '<jhi-main />',
  imports: [Main],
})
export default class App {
  private readonly iconLibrary = inject(FaIconLibrary);
  private readonly dpConfig = inject(NgbDatepickerConfig);
  private readonly inputDpConfig = inject(NgbInputDatepickerConfig);

  constructor() {
    registerLocaleData(locale);
    this.iconLibrary.addIcons(...fontAwesomeIcons);

    // Tous les calendriers : listes deroulantes mois / annee pour aller vite a une date
    // ancienne (naissance, embauche), de il y a 100 ans a dans 10 ans.
    // Les calendriers ouverts depuis un champ ont leur propre configuration : on regle les deux.
    const minDate = { year: dayjs().subtract(100, 'year').year(), month: 1, day: 1 };
    const maxDate = { year: dayjs().add(10, 'year').year(), month: 12, day: 31 };
    for (const config of [this.dpConfig, this.inputDpConfig]) {
      config.minDate = minDate;
      config.maxDate = maxDate;
      config.navigation = 'select';
    }
  }
}
