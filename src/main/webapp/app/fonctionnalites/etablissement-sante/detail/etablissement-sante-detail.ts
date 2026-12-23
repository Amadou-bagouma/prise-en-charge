import { NgClass } from '@angular/common';
import { Component, input } from '@angular/core';
import { RouterLink } from '@angular/router';

import { FontAwesomeModule } from '@fortawesome/angular-fontawesome';

import { Alert, AlertError } from 'app/shared/alert';
import { HasAnyAuthorityDirective } from 'app/shared/auth';
import { TranslateDirective } from 'app/shared/language';
import { ElementsRattaches } from 'app/shared/referentiel';
import { IEtablissementSante } from '../etablissement-sante.model';

@Component({
  selector: 'jhi-etablissement-sante-detail',
  templateUrl: './etablissement-sante-detail.html',
  imports: [ElementsRattaches, HasAnyAuthorityDirective, NgClass, FontAwesomeModule, Alert, AlertError, TranslateDirective, RouterLink],
})
export class EtablissementSanteDetail {
  readonly etablissementSante = input<IEtablissementSante | null>(null);

  previousState(): void {
    globalThis.history.back();
  }
}
