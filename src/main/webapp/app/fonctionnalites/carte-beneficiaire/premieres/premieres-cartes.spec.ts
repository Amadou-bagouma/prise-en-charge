import { beforeEach, describe, expect, it } from 'vitest';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { FaIconLibrary } from '@fortawesome/angular-fontawesome';
import { faArrowLeft, faCheck, faIdCard, faInfoCircle, faTriangleExclamation } from '@fortawesome/free-solid-svg-icons';
import { provideTranslateService } from '@ngx-translate/core';

import { AccountService } from 'app/core/auth/account.service';
import { autoConfirmer } from 'app/shared/confirm/confirm.testing';

import { PremieresCartes } from './premieres-cartes';

describe("Premières cartes d'une région", () => {
  let fixture: ComponentFixture<PremieresCartes>;
  let comp: PremieresCartes;
  let http: HttpTestingController;
  let admin: boolean;

  const requete = (method: string): ReturnType<HttpTestingController['expectOne']> =>
    http.expectOne(r => r.method === method && r.url.endsWith('/premieres-cartes'));
  const apercu = (agents: number, ayantsDroit: number): object => ({ agents, ayantsDroit, sansPhoto: 0, nonVerifies: 0 });

  beforeEach(() => {
    admin = false;
    autoConfirmer();
    TestBed.configureTestingModule({
      providers: [
        provideTranslateService(),
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: AccountService, useValue: { hasAnyAuthority: () => admin, account: signal({ region: { id: 3, nom: 'Niamey' } }) } },
      ],
    });
    TestBed.inject(FaIconLibrary).addIcons(faArrowLeft, faCheck, faIdCard, faInfoCircle, faTriangleExclamation);
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(PremieresCartes);
    comp = fixture.componentInstance;
  });

  it('établit tous les lots et cumule cartes et refus', () => {
    fixture.detectChanges();
    requete('GET').flush(apercu(30, 5));
    comp.etablir();
    requete('POST').flush({ traitees: 30, refus: [], suivant: 77 });
    expect(comp.enCours()).toBe(true);

    const second = requete('POST');
    expect(second.request.params.get('apres')).toBe('77');
    const refus = { matricule: '1234', nom: 'N', prenom: 'P', motif: 'Age limite' };
    second.flush({ traitees: 4, refus: [refus], suivant: null });
    requete('GET').flush(apercu(0, 1));
    fixture.detectChanges();

    expect(comp.etablies()).toBe(34);
    expect(comp.termine()).toBe(true);
    expect(comp.peutEtablir()).toBe(false);
    expect(fixture.nativeElement.querySelector('[data-cy="refusCartes"]').textContent).toContain('Age limite');
  });

  it('annonce une interruption sans la faire passer pour une fin', () => {
    fixture.detectChanges();
    requete('GET').flush(apercu(30, 0));
    comp.etablir();
    requete('POST').flush({ traitees: 25, refus: [], suivant: 25 });
    requete('POST').flush('', { status: 500, statusText: 'Erreur' });
    requete('GET').flush(apercu(5, 0));

    expect(comp.interrompu()).toBe(true);
    expect(comp.termine()).toBe(false);
    expect(comp.peutEtablir()).toBe(true);
  });

  it("n'établit rien quand toute la région a déjà eu ses cartes", () => {
    fixture.detectChanges();
    requete('GET').flush(apercu(0, 0));
    comp.etablir();

    http.verify();
  });

  it("attend que l'administration choisisse la région", () => {
    admin = true;
    fixture.detectChanges();
    http.expectOne(r => r.url.endsWith('api/regions')).flush([{ id: 4, nom: 'Zinder' }]);
    http.verify();

    comp.choisirRegion(4);

    expect(requete('GET').request.params.get('regionId')).toBe('4');
    expect(comp.nomRegion()).toBe('Zinder');
  });
});
