import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { TestBed } from '@angular/core/testing';
import { Event, NavigationEnd, NavigationStart, Router } from '@angular/router';

import { Subject } from 'rxjs';

import { BarreProgression, DELAI_BARRE } from './barre-progression';

describe('BarreProgression', () => {
  const evenements = new Subject<Event>();
  let barre: BarreProgression;

  beforeEach(() => {
    vi.useFakeTimers();
    TestBed.configureTestingModule({ providers: [{ provide: Router, useValue: { events: evenements } }] });
    barre = TestBed.createComponent(BarreProgression).componentInstance;
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  it('se montre quand l’écran tarde, et disparaît à son arrivée', () => {
    evenements.next(new NavigationStart(1, '/agent/1/view'));
    expect(barre.visible()).toBe(false);

    vi.advanceTimersByTime(DELAI_BARRE);
    expect(barre.visible()).toBe(true);

    evenements.next(new NavigationEnd(1, '/agent/1/view', '/agent/1/view'));
    expect(barre.visible()).toBe(false);
  });

  it('ne clignote pas quand l’écran s’ouvre aussitôt', () => {
    evenements.next(new NavigationStart(2, '/agent'));
    evenements.next(new NavigationEnd(2, '/agent', '/agent'));

    vi.advanceTimersByTime(DELAI_BARRE * 2);
    expect(barre.visible()).toBe(false);
  });
});
