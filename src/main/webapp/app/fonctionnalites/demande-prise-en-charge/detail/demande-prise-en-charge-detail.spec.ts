import { beforeEach, describe, expect, it, vi } from 'vitest';
import { HttpErrorResponse } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';

import { FaIconLibrary } from '@fortawesome/angular-fontawesome';
import { faArrowLeft, faPencilAlt, faTriangleExclamation } from '@fortawesome/free-solid-svg-icons';
import { NgbModal, NgbModalRef } from '@ng-bootstrap/ng-bootstrap/modal';
import { provideTranslateService } from '@ngx-translate/core';
import { of, throwError } from 'rxjs';

import { CONFIRMED_EVENT } from 'app/shared/confirm';
import { DemandePriseEnChargeService } from '../service/demande-prise-en-charge.service';

import { DemandePriseEnChargeDetail } from './demande-prise-en-charge-detail';

describe('DemandePriseEnCharge Management Detail Component', () => {
  let comp: DemandePriseEnChargeDetail;
  let fixture: ComponentFixture<DemandePriseEnChargeDetail>;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClientTesting(),
        provideTranslateService(),
        provideRouter(
          [
            {
              path: '**',
              loadComponent: () => import('./demande-prise-en-charge-detail').then(m => m.DemandePriseEnChargeDetail),
              resolve: { demandePriseEnCharge: () => of({ id: 17525 }) },
            },
          ],
          withComponentInputBinding(),
        ),
      ],
    });
    const library = TestBed.inject(FaIconLibrary);
    library.addIcons(faArrowLeft);
    library.addIcons(faPencilAlt, faTriangleExclamation);
  });

  beforeEach(() => {
    fixture = TestBed.createComponent(DemandePriseEnChargeDetail);
    comp = fixture.componentInstance;
  });

  describe('OnInit', () => {
    it('should load demandePriseEnCharge on init', async () => {
      const harness = await RouterTestingHarness.create();
      const instance = await harness.navigateByUrl('/', DemandePriseEnChargeDetail);

      // THEN
      expect(instance.demandePriseEnCharge()).toEqual(expect.objectContaining({ id: 17525 }));
    });
  });

  describe('PreviousState', () => {
    it('should navigate to previous state', () => {
      vi.spyOn(globalThis.history, 'back');
      comp.previousState();
      expect(globalThis.history.back).toHaveBeenCalled();
    });
  });

  describe('soumission refusée', () => {
    it.each(['soumettre', 'resoumettre'] as const)('%s liste ce qui manque au dossier', action => {
      const refus = new HttpErrorResponse({ status: 400, error: { elementsManquants: ['bénéficiaire', 'pièce requise : Devis'] } });
      vi.spyOn(TestBed.inject(DemandePriseEnChargeService), action).mockReturnValue(throwError(() => refus));
      vi.spyOn((comp as unknown as { modalService: NgbModal }).modalService, 'open').mockReturnValue({
        componentInstance: {},
        closed: of(CONFIRMED_EVENT),
      } as NgbModalRef);
      fixture.detectChanges();
      comp.current.set({ id: 17525, reference: '2612220001' });

      comp[action]();
      fixture.detectChanges();

      const alerte = (fixture.nativeElement as HTMLElement).querySelector('[data-cy="dossierIncomplet"]');
      expect(alerte?.textContent).toContain('pièce requise : Devis');
      expect(comp.isSaving()).toBe(false);
    });
  });

  it('compare les pièces jointes à celles que les soins exigent', () => {
    comp.current.set({
      id: 1,
      typeSoins: [
        { id: 1, piecesRequises: ['Ordonnance', 'Devis'] },
        { id: 2, piecesRequises: ['Ordonnance'] },
      ],
    });
    comp.pieces.set([{ id: 5, naturePiece: 'Ordonnance' }]);

    expect(comp.piecesAttendues()).toEqual([
      { nature: 'Ordonnance', fournie: true },
      { nature: 'Devis', fournie: false },
    ]);
  });
});
