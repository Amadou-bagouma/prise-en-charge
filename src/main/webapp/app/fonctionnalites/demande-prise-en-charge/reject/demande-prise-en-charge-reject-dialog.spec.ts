import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { NgbActiveModal } from '@ng-bootstrap/ng-bootstrap/modal';
import { provideTranslateService } from '@ngx-translate/core';
import { of } from 'rxjs';

import { DemandePriseEnChargeService } from '../service/demande-prise-en-charge.service';

import { DEMANDE_REJECTED_EVENT, DemandePriseEnChargeRejectDialog } from './demande-prise-en-charge-reject-dialog';

describe('Retour d’une demande à son auteur', () => {
  let fixture: ComponentFixture<DemandePriseEnChargeRejectDialog>;
  let comp: DemandePriseEnChargeRejectDialog;
  const fenetre = { close: vi.fn(), dismiss: vi.fn() };
  const service = { rejeter: vi.fn(() => of({})) };

  beforeEach(() => {
    vi.clearAllMocks();
    TestBed.configureTestingModule({
      providers: [
        provideTranslateService(),
        { provide: NgbActiveModal, useValue: fenetre },
        { provide: DemandePriseEnChargeService, useValue: service },
      ],
    });
    fixture = TestBed.createComponent(DemandePriseEnChargeRejectDialog);
    comp = fixture.componentInstance;
    comp.demandePriseEnCharge = { id: 7, reference: '261222007' };
    fixture.detectChanges();
  });

  it('explique qu’un motif est attendu, sans rien envoyer', () => {
    comp.confirmReject(7);
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Indiquez ce qui est à corriger');
    expect(service.rejeter).not.toHaveBeenCalled();
  });

  it('ajoute un motif fréquent sans effacer ce qui est écrit', () => {
    comp.motif = 'Devis à joindre';
    comp.ajouterMotif('Document illisible');

    expect(comp.motif).toBe('Devis à joindre\nDocument illisible : ');
  });

  it('envoie le motif', () => {
    comp.motif = ' Devis à joindre ';
    comp.confirmReject(7);

    expect(service.rejeter).toHaveBeenCalledWith(7, 'Devis à joindre');
    expect(fenetre.close).toHaveBeenCalledWith(DEMANDE_REJECTED_EVENT);
  });
});
