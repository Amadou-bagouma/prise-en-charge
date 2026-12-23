import { Component, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NavigationCancel, NavigationEnd, NavigationError, NavigationSkipped, NavigationStart, Router } from '@angular/router';

import { distinctUntilChanged, filter, map, of, switchMap, timer } from 'rxjs';

/** En deçà, l'écran suivant est déjà là : une barre ne ferait que clignoter. */
export const DELAI_BARRE = 150;

/**
 * La barre qui court en haut de l'écran pendant qu'un autre s'ouvre.
 *
 * Une fiche attend ses données avant de s'afficher : sans elle, le clic semblait n'avoir rien fait,
 * et l'on cliquait de nouveau.
 */
@Component({
  selector: 'jhi-barre-progression',
  template: `
    @if (visible()) {
      <div class="pec-progression" role="progressbar" aria-label="Ouverture de l’écran" data-cy="barreProgression"><i></i></div>
    }
  `,
})
export class BarreProgression {
  readonly visible = toSignal(
    inject(Router).events.pipe(
      filter(
        evenement =>
          evenement instanceof NavigationStart ||
          evenement instanceof NavigationEnd ||
          evenement instanceof NavigationCancel ||
          evenement instanceof NavigationError ||
          evenement instanceof NavigationSkipped,
      ),
      switchMap(evenement => (evenement instanceof NavigationStart ? timer(DELAI_BARRE).pipe(map(() => true)) : of(false))),
      distinctUntilChanged(),
    ),
    { initialValue: false },
  );
}
