import { beforeEach, describe, expect, it, vi } from 'vitest';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { FaIconLibrary } from '@fortawesome/angular-fontawesome';
import { faArrowLeft, faPrint } from '@fortawesome/free-solid-svg-icons';
import { provideTranslateService } from '@ngx-translate/core';
import { of } from 'rxjs';

import { AccountService } from 'app/core/auth/account.service';

import { CartesRegionPrint } from './cartes-region-print';
import { MENTIONS_VIDES, MentionsCarteService } from './mentions-carte.service';

describe("Impression des cartes d'une région", () => {
  let fixture: ComponentFixture<CartesRegionPrint>;
  let comp: CartesRegionPrint;
  let http: HttpTestingController;
  let admin: boolean;

  const carte = (id: number, typeBeneficiaire = 'AGENT'): object => ({ id, typeBeneficiaire, nom: `N${id}` });
  const lot = (page: number): ReturnType<HttpTestingController['expectOne']> =>
    http.expectOne(r => r.url.endsWith('/impression-region') && r.params.get('page') === String(page));

  beforeEach(() => {
    admin = false;
    TestBed.configureTestingModule({
      providers: [
        provideTranslateService(),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: AccountService, useValue: { hasAnyAuthority: () => admin, account: signal({ region: { id: 3, nom: 'Niamey' } }) } },
        { provide: MentionsCarteService, useValue: { charger: () => of(MENTIONS_VIDES) } },
      ],
    });
    TestBed.inject(FaIconLibrary).addIcons(faArrowLeft, faPrint);
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(CartesRegionPrint);
    comp = fixture.componentInstance;
  });

  it("charge tous les lots avant de permettre l'impression", () => {
    const imprimer = vi.spyOn(globalThis, 'print').mockImplementation(() => undefined);
    fixture.detectChanges();
    lot(0).flush(
      Array.from({ length: 50 }, (_, i) => carte(i + 1)),
      { headers: { 'X-Total-Count': '51' } },
    );
    comp.print();
    expect(imprimer).not.toHaveBeenCalled();

    lot(1).flush([carte(51, 'AYANT_DROIT')], { headers: { 'X-Total-Count': '51' } });
    fixture.detectChanges();

    expect(comp.nombreAgents()).toBe(50);
    expect(fixture.nativeElement.querySelectorAll('[data-cy="carteRecto"]')).toHaveLength(51);
    comp.print();
    expect(imprimer).toHaveBeenCalledOnce();
  });

  it("n'imprime rien si un lot manque", () => {
    fixture.detectChanges();
    lot(0).flush(
      Array.from({ length: 50 }, (_, i) => carte(i + 1)),
      { headers: { 'X-Total-Count': '51' } },
    );
    lot(1).flush('', { status: 500, statusText: 'Erreur' });

    expect(comp.cartes()).toHaveLength(0);
    expect(comp.peutImprimer()).toBe(false);
  });

  it("attend que l'administration choisisse la région", () => {
    admin = true;
    fixture.detectChanges();
    http.expectOne(r => r.url.endsWith('api/regions')).flush([{ id: 4, nom: 'Zinder' }]);
    http.expectNone(r => r.url.endsWith('/impression-region'));

    comp.choisirRegion(4);

    expect(lot(0).request.params.get('regionId')).toBe('4');
  });
});
