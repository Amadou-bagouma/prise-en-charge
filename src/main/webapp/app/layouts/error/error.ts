import { Component, OnDestroy, OnInit, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';

import { FontAwesomeModule } from '@fortawesome/angular-fontawesome';

import { TranslateService } from '@ngx-translate/core';
import { Subscription } from 'rxjs';

import { TranslateDirective } from 'app/shared/language';

@Component({
  selector: 'jhi-error',
  imports: [TranslateDirective, RouterLink, FontAwesomeModule],
  templateUrl: './error.html',
})
export default class Error implements OnInit, OnDestroy {
  readonly errorMessage = signal<string | undefined>(undefined);
  readonly titleKey = signal('error.genericTitle');
  errorKey?: string;
  langChangeSubscription?: Subscription;

  private readonly translateService = inject(TranslateService);
  private readonly route = inject(ActivatedRoute);

  ngOnInit(): void {
    this.route.data.subscribe(routeData => {
      if (routeData.errorMessage) {
        this.errorKey = routeData.errorMessage;
        this.titleKey.set(routeData.errorMessage === 'error.http.403' ? 'error.accessDeniedTitle' : 'error.notFoundTitle');
        this.getErrorMessageTranslation();
        this.langChangeSubscription = this.translateService.onLangChange.subscribe(() => this.getErrorMessageTranslation());
      } else {
        this.titleKey.set('error.genericTitle');
        this.errorMessage.set('');
      }
    });
  }

  ngOnDestroy(): void {
    if (this.langChangeSubscription) {
      this.langChangeSubscription.unsubscribe();
    }
  }

  private getErrorMessageTranslation(): void {
    this.errorMessage.set('');
    if (this.errorKey) {
      this.translateService.get(this.errorKey).subscribe(translatedErrorMessage => {
        this.errorMessage.set(translatedErrorMessage);
      });
    }
  }
}
