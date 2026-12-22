import { HttpContext, HttpContextToken, HttpEvent, HttpInterceptorFn, HttpResponse } from '@angular/common/http';
import { Service, inject } from '@angular/core';

import { Observable, filter, shareReplay, tap } from 'rxjs';

import { StateStorageService } from 'app/core/auth';

/** Durée pendant laquelle une liste du référentiel est resservie sans rappeler le serveur. */
export const DUREE_CACHE_REFERENTIEL = 2 * 60 * 1000;

const EN_CACHE = new HttpContextToken<boolean>(() => false);

/** Les listes qui décrivent l'institution : lues par tous les formulaires, modifiées rarement. */
const REFERENTIELS = /\/?api\/(regions|directions|gestions|fonctions|type-soins|etablissement-santes)(\/|\?|$)/;

/** À passer aux appels qui remplissent une liste de choix ; les écrans de liste, eux, lisent toujours le serveur. */
export const avecCacheReferentiel = (): HttpContext => new HttpContext().set(EN_CACHE, true);

interface Entree {
  expireA: number;
  reponse$: Observable<HttpEvent<unknown>>;
}

@Service()
export class CacheReferentiel {
  private readonly entrees = new Map<string, Entree>();
  private jeton: string | null = null;

  /**
   * Rend la réponse gardée, ou lance l'appel et la garde. Deux demandes simultanées ne font qu'un
   * appel.
   *
   * Les établissements sont bornés à la région du compte : un changement de compte vide tout.
   */
  lire(cle: string, jeton: string | null, appeler: () => Observable<HttpEvent<unknown>>): Observable<HttpEvent<unknown>> {
    if (jeton !== this.jeton) {
      this.vider();
      this.jeton = jeton;
    }
    const connue = this.entrees.get(cle);
    if (connue && connue.expireA > Date.now()) {
      return connue.reponse$;
    }
    const reponse$ = appeler().pipe(
      filter(evenement => evenement instanceof HttpResponse),
      // Un échec ne se garde pas : la prochaine ouverture du formulaire doit réessayer.
      tap({ error: () => this.entrees.delete(cle) }),
      shareReplay(1),
    );
    this.entrees.set(cle, { expireA: Date.now() + DUREE_CACHE_REFERENTIEL, reponse$ });
    return reponse$;
  }

  vider(): void {
    this.entrees.clear();
  }
}

export const cacheReferentielInterceptor: HttpInterceptorFn = (req, next) => {
  if (!REFERENTIELS.test(req.url)) {
    return next(req);
  }
  const cache = inject(CacheReferentiel);
  if (req.method !== 'GET') {
    // Vidé avant et après : une lecture partie pendant l'enregistrement rendrait l'ancienne liste.
    cache.vider();
    return next(req).pipe(tap(evenement => evenement instanceof HttpResponse && cache.vider()));
  }
  if (!req.context.get(EN_CACHE)) {
    return next(req);
  }
  return cache.lire(req.urlWithParams, inject(StateStorageService).getAuthenticationToken(), () => next(req));
};
