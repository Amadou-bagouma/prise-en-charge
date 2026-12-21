import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';

import { StatutDemande } from 'app/fonctionnalites/enumerations/statut-demande.model';

import { PilotageDemandesService } from './pilotage-demandes.service';

describe('PilotageDemandesService', () => {
  let service: PilotageDemandesService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(PilotageDemandesService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpMock.verify());

  it('loads grouped status counts for the selected period', () => {
    const maintenant = Date.now();
    service.charger(30);

    const request = httpMock.expectOne(req => req.method === 'GET' && req.url.endsWith('/pilotage'));
    expect(Date.parse(request.request.params.get('dateFin')!)).toBeGreaterThanOrEqual(maintenant);
    expect(Date.parse(request.request.params.get('dateFin')!)).toBeLessThanOrEqual(Date.now());
    expect(Date.parse(request.request.params.get('dateDebut')!)).toBeLessThan(Date.parse(request.request.params.get('dateFin')!));
    expect(Date.parse(request.request.params.get('dateFin')!) - Date.parse(request.request.params.get('dateDebut')!)).toBe(
      30 * 24 * 60 * 60 * 1000,
    );

    request.flush([
      { statut: StatutDemande.NOUVELLE, nombre: 2 },
      { statut: StatutDemande.VALIDEE, nombre: 1 },
    ]);

    expect(service.statuts()).toHaveLength(2);
    expect(service.total()).toBe(3);
    expect(service.enChargement()).toBe(false);
    expect(service.erreur()).toBe(false);
  });
});
