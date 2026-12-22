import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { StateStorageService } from 'app/core/auth';

import { DUREE_CACHE_REFERENTIEL, avecCacheReferentiel, cacheReferentielInterceptor } from './cache-referentiel';

describe('cache du référentiel', () => {
  let http: HttpClient;
  let serveur: HttpTestingController;
  let jeton: string;
  const lire = (): unknown[] => {
    const recu: unknown[] = [];
    http.get('api/regions', { context: avecCacheReferentiel() }).subscribe({ next: r => recu.push(r), error: () => recu.push('erreur') });
    return recu;
  };

  beforeEach(() => {
    vi.useFakeTimers();
    jeton = 'awa';
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([cacheReferentielInterceptor])),
        provideHttpClientTesting(),
        { provide: StateStorageService, useValue: { getAuthenticationToken: () => jeton } },
      ],
    });
    http = TestBed.inject(HttpClient);
    serveur = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    serveur.verify();
    vi.useRealTimers();
  });

  it('ne fait qu’un appel pour plusieurs lectures, même simultanées', () => {
    const a = lire();
    const b = lire();
    serveur.expectOne('api/regions').flush(['Niamey']);

    expect([a, b, lire()]).toEqual([[['Niamey']], [['Niamey']], [['Niamey']]]);
  });

  it('relit le serveur passé le délai', () => {
    lire();
    serveur.expectOne('api/regions').flush([]);
    vi.advanceTimersByTime(DUREE_CACHE_REFERENTIEL + 1);

    lire();
    serveur.expectOne('api/regions').flush([]);
  });

  it('relit le serveur après une modification', () => {
    lire();
    serveur.expectOne('api/regions').flush([]);
    http.post('api/regions', {}).subscribe();
    serveur.expectOne({ method: 'POST' }).flush({});

    lire();
    serveur.expectOne('api/regions').flush([]);
  });

  it('ne sert pas à un compte ce qui a été lu par un autre', () => {
    lire();
    serveur.expectOne('api/regions').flush(['Niamey']);
    jeton = 'ibrahim';

    const recu = lire();
    serveur.expectOne('api/regions').flush(['Zinder']);
    expect(recu).toEqual([['Zinder']]);
  });

  it('ne garde pas un échec', () => {
    expect(lire()).toEqual([]);
    serveur.expectOne('api/regions').flush(null, { status: 500, statusText: 'Erreur' });

    lire();
    serveur.expectOne('api/regions').flush([]);
  });

  it('laisse les écrans de liste lire le serveur', () => {
    lire();
    serveur.expectOne('api/regions').flush([]);

    http.get('api/regions').subscribe();
    serveur.expectOne('api/regions').flush([]);
  });
});
