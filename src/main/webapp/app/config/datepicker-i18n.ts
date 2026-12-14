import { Injectable, inject } from '@angular/core';
import { NgbDateStruct, NgbDatepickerI18n } from '@ng-bootstrap/ng-bootstrap/datepicker';
import { TranslateService } from '@ngx-translate/core';

/**
 * Noms des mois et des jours des calendriers dans la langue choisie dans l'application
 * (francais par defaut), au lieu de l'anglais impose par LOCALE_ID.
 * Le navigateur fournit les noms (Intl), il n'y a donc pas de liste a maintenir.
 */
@Injectable()
export class DatepickerI18n extends NgbDatepickerI18n {
  private readonly translateService = inject(TranslateService);

  getWeekdayLabel(weekday: number, width?: 'long' | 'short' | 'narrow'): string {
    // weekday : 1 = lundi ... 7 = dimanche. Le 1er janvier 2024 etait un lundi.
    const date = new Date(Date.UTC(2024, 0, weekday));
    const style = width ?? 'short';
    return capitaliser(this.format({ weekday: style }, date));
  }

  getMonthShortName(month: number): string {
    return capitaliser(this.format({ month: 'short' }, new Date(Date.UTC(2024, month - 1, 1))));
  }

  getMonthFullName(month: number): string {
    return capitaliser(this.format({ month: 'long' }, new Date(Date.UTC(2024, month - 1, 1))));
  }

  getDayAriaLabel(date: NgbDateStruct): string {
    return this.format(
      { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' },
      new Date(Date.UTC(date.year, date.month - 1, date.day)),
    );
  }

  private format(options: Intl.DateTimeFormatOptions, date: Date): string {
    const langue = this.translateService.getCurrentLang() ?? 'fr';
    return new Intl.DateTimeFormat(langue, { ...options, timeZone: 'UTC' }).format(date);
  }
}

function capitaliser(texte: string): string {
  return texte.charAt(0).toUpperCase() + texte.slice(1);
}
