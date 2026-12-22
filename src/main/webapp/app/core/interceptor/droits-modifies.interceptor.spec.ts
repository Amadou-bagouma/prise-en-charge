import { describe, expect, it, vi } from 'vitest';
import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { of } from 'rxjs';

import { AccountService } from 'app/core/auth';

import { droitsModifiesInterceptor } from './droits-modifies.interceptor';

describe('droitsModifiesInterceptor', () => {
  it('relit le compte une seule fois quand le serveur refuse plusieurs appels', () => {
    const identity = vi.fn(() => of(null));
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([droitsModifiesInterceptor])),
        provideHttpClientTesting(),
        { provide: AccountService, useValue: { identity, isAuthenticated: () => true } },
      ],
    });
    const http = TestBed.inject(HttpClient);
    const serveur = TestBed.inject(HttpTestingController);

    for (const url of ['api/agents', 'api/taches']) {
      http.get(url).subscribe({ error: vi.fn() });
      serveur.expectOne(url).flush(null, { status: 403, statusText: 'Forbidden' });
    }

    expect(identity).toHaveBeenCalledExactlyOnceWith(true);
  });
});
