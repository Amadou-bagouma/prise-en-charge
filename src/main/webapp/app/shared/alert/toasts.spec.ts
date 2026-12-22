import { beforeEach, describe, expect, it } from 'vitest';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { FaIconLibrary } from '@fortawesome/angular-fontawesome';
import { provideTranslateService } from '@ngx-translate/core';

import { fontAwesomeIcons } from 'app/config/font-awesome-icons';
import { AlertService, EventManager } from 'app/core/util';

import { Toasts } from './toasts';

describe('Toasts', () => {
  let fixture: ComponentFixture<Toasts>;
  let service: AlertService;
  const page = (): HTMLElement => {
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  };

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideTranslateService()] });
    TestBed.inject(FaIconLibrary).addIcons(...fontAwesomeIcons);
    service = TestBed.inject(AlertService);
    fixture = TestBed.createComponent(Toasts);
  });

  it.each([
    ['success', 'status'],
    ['info', 'status'],
    ['warning', 'alert'],
    ['danger', 'alert'],
  ] as const)('montre une alerte de type %s', (type, role) => {
    service.addAlert({ type, message: 'Dossier 12' });

    const toast = page().querySelector(`[data-cy="toast-${type}"]`);
    expect(toast?.textContent).toContain('Dossier 12');
    expect(toast?.getAttribute('role')).toBe(role);
  });

  it('montre les erreurs du serveur, une seule fois quand elles se répètent', () => {
    const eventManager = TestBed.inject(EventManager);
    eventManager.broadcast({ name: 'peccnssApp.httpError', content: { status: 0 } });
    eventManager.broadcast({ name: 'peccnssApp.httpError', content: { status: 0 } });

    expect(page().querySelectorAll('[data-cy="toast-danger"]')).toHaveLength(1);
    expect(page().textContent).toContain('× 2');
  });

  it('se ferme au clic, ou quand sa durée est écoulée', () => {
    service.addAlert({ type: 'success', message: 'Un' });
    service.addAlert({ type: 'info', message: 'Deux' });

    page().querySelector<HTMLElement>('[data-cy="toast-success"] button')?.click();
    expect(page().querySelector('[data-cy="toast-success"]')).toBeNull();

    page().querySelector('[data-cy="toast-info"] .toast-app__duree')?.dispatchEvent(new Event('animationend'));
    expect(page().querySelector('[data-cy="toast-info"]')).toBeNull();
  });

  it('n’en montre pas plus de quatre à la fois', () => {
    for (const n of [1, 2, 3, 4, 5]) {
      service.addAlert({ type: 'info', message: `Alerte ${n}` });
    }

    expect(page().querySelectorAll('[data-cy="toast-info"]')).toHaveLength(4);
    expect(page().textContent).not.toContain('Alerte 1');
  });
});
