import { describe, expect, it } from 'vitest';
import { TestBed } from '@angular/core/testing';

import { provideTranslateService } from '@ngx-translate/core';

import { AlertService } from 'app/core/util';

import { Alert } from './alert';

describe('Alert Component', () => {
  it('laisse le message en place quand on quitte l’écran', () => {
    TestBed.configureTestingModule({ providers: [provideTranslateService()] });
    const service = TestBed.inject(AlertService);
    const fixture = TestBed.createComponent(Alert);
    service.addAlert({ type: 'success', message: 'Agent enregistré' });

    fixture.destroy();

    expect(service.get()).toHaveLength(1);
  });
});
