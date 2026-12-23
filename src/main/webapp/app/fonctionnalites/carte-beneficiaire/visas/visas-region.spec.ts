import { beforeEach, describe, expect, it } from 'vitest';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { FaIconLibrary } from '@fortawesome/angular-fontawesome';
import { faArrowLeft, faCheck, faInfoCircle, faTriangleExclamation } from '@fortawesome/free-solid-svg-icons';
import { provideTranslateService } from '@ngx-translate/core';

import { AccountService } from 'app/core/auth/account.service';
import { autoConfirmer } from 'app/shared/confirm/confirm.testing';
import { ICartesAViser } from '../carte-beneficiaire.model';

import { VisasRegion } from './visas-region';

describe("Visa des cartes d'une région", () => {
  let fixture: ComponentFixture<VisasRegion>;
  let comp: VisasRegion;
  let http: HttpTestingController;
  let admin: boolean;

  const requete = (method: string): ReturnType<HttpTestingController['expectOne']> =>
    http.expectOne(r => r.method === method && r.url.endsWith('/visas-region'));
  const premier = (nombre: number): ICartesAViser => ({
    etape: 'EN_ATTENTE_VALIDATION_DRH_1',
    nombre,
    sansPhoto: 0,
    derniere: nombre ? 90 : null,
  });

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
    TestBed.inject(FaIconLibrary).addIcons(faArrowLeft, faCheck, faInfoCircle, faTriangleExclamation);
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(VisasRegion);
    comp = fixture.componentInstance;
  });

  it('vise tous les lots sans dépasser ce qui a été annoncé', () => {
    fixture.detectChanges();
    requete('GET').flush([premier(52)]);
    comp.viser(premier(52));
    const lot = requete('POST');
    expect(lot.request.params.get('etape')).toBe('EN_ATTENTE_VALIDATION_DRH_1');
    lot.flush({ traitees: 50, refus: [], suivant: 77 });
    expect(comp.enCours()).toBe(true);

    const second = requete('POST');
    expect(second.request.params.get('apres')).toBe('77');
    expect(second.request.params.get('derniere')).toBe('90');
    second.flush({ traitees: 1, refus: [{ matricule: '1234', nom: 'N', prenom: 'P', motif: 'Droit terminé' }], suivant: null });
    requete('GET').flush([premier(1)]);
    fixture.detectChanges();

    expect(comp.bilan()).toMatchObject({ visees: 51, etat: 'TERMINE' });
    expect(fixture.nativeElement.querySelector('[data-cy="refusCartes"]').textContent).toContain('Droit terminé');
    // La carte refusée le serait encore : elle n'est pas reproposée.
    expect(fixture.nativeElement.querySelector('[data-cy="viserCartes"]')).toBeNull();
  });

  it('annonce une interruption sans la faire passer pour une fin', () => {
    fixture.detectChanges();
    requete('GET').flush([premier(3)]);
    comp.viser(premier(3));
    requete('POST').flush('', { status: 500, statusText: 'Erreur' });
    requete('GET').flush([premier(3)]);
    fixture.detectChanges();

    expect(comp.bilan()?.etat).toBe('INTERROMPU');
    expect(fixture.nativeElement.querySelector('[data-cy="viserCartes"]')).not.toBeNull();
  });

  it("n'envoie rien quand aucune carte n'attend", () => {
    fixture.detectChanges();
    requete('GET').flush([premier(0)]);
    comp.viser(premier(0));

    http.verify();
  });

  it("attend que l'administration choisisse la région", () => {
    admin = true;
    fixture.detectChanges();
    http.expectOne(r => r.url.endsWith('api/regions')).flush([{ id: 4, nom: 'Zinder' }]);
    http.verify();

    comp.choisirRegion(4);

    expect(requete('GET').request.params.get('regionId')).toBe('4');
    expect(comp.filtreListe(premier(1))).toEqual({ statutValidation: 'EN_ATTENTE_VALIDATION_DRH_1', 'filter[regionId.equals]': 4 });
  });
});
