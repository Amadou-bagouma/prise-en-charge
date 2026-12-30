import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { ApplicationConfig, LOCALE_ID, inject } from '@angular/core';
import { Title } from '@angular/platform-browser';
import {
  NavigationError,
  Router,
  RouterFeatures,
  TitleStrategy,
  provideRouter,
  withComponentInputBinding,
  withDebugTracing,
  withNavigationErrorHandler,
} from '@angular/router';
import { provideServiceWorker } from '@angular/service-worker';

import { NgbDateAdapter, NgbDateParserFormatter, NgbDatepickerI18n } from '@ng-bootstrap/ng-bootstrap/datepicker';
import { environment } from 'environments/environment';

import { cacheReferentielInterceptor } from 'app/core/cache/cache-referentiel';
import { authExpiredInterceptor } from 'app/core/interceptor/auth-expired.interceptor';
import { authInterceptor } from 'app/core/interceptor/auth.interceptor';
import { droitsModifiesInterceptor } from 'app/core/interceptor/droits-modifies.interceptor';
import { errorHandlerInterceptor } from 'app/core/interceptor/error-handler.interceptor';
import { notificationInterceptor } from 'app/core/interceptor/notification.interceptor';

import './config/dayjs';
import { provideTranslation } from 'app/shared/language';

import { AppPageTitleStrategy } from './app-page-title-strategy';
import routes from './app.routes';
import { NgbDateDayjsAdapter } from './config/datepicker-adapter';
import { DateFrancaiseParserFormatter } from './config/datepicker-format';
import { DatepickerI18n } from './config/datepicker-i18n';

const routerFeatures: RouterFeatures[] = [
  withComponentInputBinding(),
  withNavigationErrorHandler((e: NavigationError) => {
    const router = inject(Router);
    if (e.error.status === 403) {
      router.navigate(['/accessdenied']);
    } else if (e.error.status === 404) {
      router.navigate(['/404']);
    } else if (e.error.status === 401) {
      router.navigate(['/login']);
    } else {
      router.navigate(['/error']);
    }
  }),
];
if (environment.DEBUG_INFO_ENABLED) {
  routerFeatures.push(withDebugTracing());
}

export const appConfig: ApplicationConfig = {
  providers: [
    provideTranslation(),
    provideRouter(routes, ...routerFeatures),
    // Set this to true to enable service worker (PWA)
    provideServiceWorker('ngsw-worker.js', { enabled: false }),
    provideHttpClient(
      withInterceptors([
        // En premier : ce qui est resservi du cache ne doit repasser par aucun autre.
        cacheReferentielInterceptor,
        authInterceptor,
        authExpiredInterceptor,
        droitsModifiesInterceptor,
        errorHandlerInterceptor,
        notificationInterceptor,
      ]),
    ),
    Title,
    { provide: LOCALE_ID, useValue: 'en' },
    { provide: NgbDateAdapter, useClass: NgbDateDayjsAdapter },
    { provide: NgbDateParserFormatter, useClass: DateFrancaiseParserFormatter },
    { provide: NgbDatepickerI18n, useClass: DatepickerI18n },
    { provide: TitleStrategy, useClass: AppPageTitleStrategy },
  ],
};
