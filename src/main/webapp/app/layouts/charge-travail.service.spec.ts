import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';

import { AccountService } from 'app/core/auth';

import { ChargeTravailService } from './charge-travail.service';

describe('ChargeTravailService', () => {
  let service: ChargeTravailService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        {
          provide: AccountService,
          useValue: {
            account: signal({ login: 'gestionnaire' }),
            hasAnyAuthority: () => false,
          },
        },
      ],
    });

    service = TestBed.inject(ChargeTravailService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpMock.verify());

  it('counts upcoming and overdue open demandes and exposes matching date filters', () => {
    service.rafraichir();

    const requests = httpMock.match(request => request.method === 'GET' && request.url.endsWith('/count'));
    expect(requests).toHaveLength(5);

    const upcoming = requests.find(request => request.request.params.has('dateEcheance.greaterThan'))?.request;
    expect(upcoming?.params.get('dateEcheance.greaterThan')).toBe(service.dateReferenceEcheances());
    expect(upcoming?.params.get('dateEcheance.lessThan')).toBe(service.dateLimiteEcheancesProches());
    expect(upcoming?.params.getAll('statut.notIn')).toEqual(['VALIDEE', 'REJETEE', 'EXPIREE', 'ANNULEE', 'CLOTUREE']);

    const overdue = requests.find(
      request => request.request.params.has('dateEcheance.lessThan') && !request.request.params.has('dateEcheance.greaterThan'),
    )?.request;
    expect(overdue?.params.get('dateEcheance.lessThan')).toBe(service.dateReferenceEcheances());
    expect(overdue?.params.getAll('statut.notIn')).toEqual(['VALIDEE', 'REJETEE', 'EXPIREE', 'ANNULEE', 'CLOTUREE']);

    requests.forEach((request, index) => request.flush(index + 1));

    expect(service.demandesEcheanceProche()).toBe(4);
    expect(service.demandesEcheanceDepassee()).toBe(5);
  });
});
