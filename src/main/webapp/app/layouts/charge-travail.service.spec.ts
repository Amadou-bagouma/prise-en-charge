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
  let droits: string[];

  beforeEach(() => {
    droits = ['ROLE_DEMANDE_CONSULTER', 'ROLE_TACHE_CONSULTER', 'ROLE_NOTIFICATION_CONSULTER'];
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        {
          provide: AccountService,
          useValue: {
            account: signal({ login: 'gestionnaire' }),
            hasAnyAuthority: (demandes: string[] | string) => [demandes].flat().some(droit => droits.includes(droit)),
          },
        },
      ],
    });

    service = TestBed.inject(ChargeTravailService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpMock.verify());

  it('compte les dossiers ouverts dont l’échéance est dépassée ou tombe sous trois jours', () => {
    service.rafraichir();

    const requetes = httpMock.match(requete => requete.method === 'GET' && requete.url.endsWith('/count'));
    expect(requetes).toHaveLength(5);

    const depassees = requetes.find(({ request }) => request.params.has('dateEcheance.lessThan'))!.request.params;
    const proches = requetes.find(({ request }) => request.params.has('dateEcheance.greaterThanOrEqual'))!.request.params;

    // Les deux comptes se rejoignent à l'instant présent : aucun dossier n'est compté deux fois, ni oublié.
    const maintenant = depassees.get('dateEcheance.lessThan')!;
    expect(proches.get('dateEcheance.greaterThanOrEqual')).toBe(maintenant);
    expect(Date.parse(proches.get('dateEcheance.lessThanOrEqual')!) - Date.parse(maintenant)).toBe(3 * 24 * 60 * 60 * 1000);

    // Un dossier clos n'attend plus personne.
    for (const params of [depassees, proches]) {
      const statuts = params.getAll('statut.in');
      expect(statuts).toContain('EN_SAISIE');
      for (const clos of ['VALIDEE', 'REJETEE', 'EXPIREE', 'ANNULEE', 'CLOTUREE']) {
        expect(statuts).not.toContain(clos);
      }
    }

    requetes.forEach((requete, index) => requete.flush(index + 1));

    expect(service.demandes()).toBe(1);
    expect(service.taches()).toBe(2);
    expect(service.notifications()).toBe(3);
    expect(service.demandesEcheanceDepassee()).toBe(4);
    expect(service.demandesEcheanceProche()).toBe(5);
  });

  it('ne demande pas un compteur que le compte n’a pas le droit de lire', () => {
    droits = ['ROLE_NOTIFICATION_CONSULTER'];

    service.rafraichir();

    const requetes = httpMock.match(requete => requete.url.endsWith('/count'));
    expect(requetes).toHaveLength(1);
    expect(requetes[0].request.url).toContain('api/notifications/count');
    requetes[0].flush(4);

    expect(service.notifications()).toBe(4);
    expect(service.demandes()).toBeUndefined();
    expect(service.taches()).toBeUndefined();
  });

  it('demande tous les compteurs pour un administrateur', () => {
    droits = ['ROLE_ADMIN'];

    service.rafraichir();

    expect(httpMock.match(requete => requete.url.endsWith('/count'))).toHaveLength(5);
  });

  it('laisse vide un compteur indisponible, sans perdre les autres', () => {
    service.rafraichir();

    const requetes = httpMock.match(requete => requete.url.endsWith('/count'));
    requetes.forEach((requete, index) =>
      index === 1 ? requete.flush(null, { status: 500, statusText: 'Erreur' }) : requete.flush(index + 1),
    );

    expect(service.taches()).toBeUndefined();
    expect(service.demandes()).toBe(1);
  });
});
