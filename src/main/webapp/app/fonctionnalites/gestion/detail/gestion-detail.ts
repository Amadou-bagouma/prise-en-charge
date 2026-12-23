import { Component, input } from '@angular/core';
import { RouterLink } from '@angular/router';

import { FontAwesomeModule } from '@fortawesome/angular-fontawesome';

import { Alert, AlertError } from 'app/shared/alert';
import { HasAnyAuthorityDirective } from 'app/shared/auth';
import { TranslateDirective } from 'app/shared/language';
import { ElementsRattaches } from 'app/shared/referentiel';
import { IGestion } from '../gestion.model';

@Component({
  selector: 'jhi-gestion-detail',
  templateUrl: './gestion-detail.html',
  imports: [ElementsRattaches, HasAnyAuthorityDirective, FontAwesomeModule, Alert, AlertError, TranslateDirective, RouterLink],
})
export class GestionDetail {
  readonly gestion = input<IGestion | null>(null);

  previousState(): void {
    globalThis.history.back();
  }
}
