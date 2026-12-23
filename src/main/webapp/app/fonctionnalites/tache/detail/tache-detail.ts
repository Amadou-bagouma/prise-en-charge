import { Component, inject, input } from '@angular/core';
import { RouterLink } from '@angular/router';

import { FontAwesomeModule } from '@fortawesome/angular-fontawesome';

import { LienPermisPipe } from 'app/shared/auth';
import { Alert, AlertError } from 'app/shared/alert';
import { AccountService } from 'app/core/auth';
import { FormatMediumDatetimePipe } from 'app/shared/date';
import { Authority } from 'app/shared/jhipster/constants';
import { TranslateDirective } from 'app/shared/language';
import { ITache } from '../tache.model';

@Component({
  selector: 'jhi-tache-detail',
  templateUrl: './tache-detail.html',
  imports: [LienPermisPipe, FontAwesomeModule, Alert, AlertError, TranslateDirective, RouterLink, FormatMediumDatetimePipe],
})
export class TacheDetail {
  protected readonly Authority = Authority;
  protected readonly accountService = inject(AccountService);
  readonly tache = input<ITache | null>(null);

  previousState(): void {
    globalThis.history.back();
  }
}
