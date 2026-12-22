import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';

import { tap } from 'rxjs';

import { AccountService } from 'app/core/auth';

const DELAI_ENTRE_RELECTURES = 30_000;
let derniereRelecture = -Infinity;

/**
 * Un refus du serveur signale souvent que les droits ont changé depuis la connexion : le compte
 * est relu, et le menu comme les boutons se remettent d'accord avec ce qui est réellement permis.
 */
export const droitsModifiesInterceptor: HttpInterceptorFn = (req, next) => {
  const accountService = inject(AccountService);

  return next(req).pipe(
    tap({
      error(err: HttpErrorResponse) {
        const maintenant = Date.now();
        // Un écran peut essuyer plusieurs refus d'un coup : une seule relecture suffit.
        if (
          err.status === 403 &&
          !req.url.includes('api/account') &&
          accountService.isAuthenticated() &&
          maintenant - derniereRelecture > DELAI_ENTRE_RELECTURES
        ) {
          derniereRelecture = maintenant;
          accountService.identity(true).subscribe();
        }
      },
    }),
  );
};
