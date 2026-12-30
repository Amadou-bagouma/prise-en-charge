import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { FaIconLibrary } from '@fortawesome/angular-fontawesome';
import { faInfoCircle } from '@fortawesome/free-solid-svg-icons';
import { NgbActiveModal } from '@ng-bootstrap/ng-bootstrap/modal';

import { MotifDialog } from './motif-dialog';

describe('MotifDialog', () => {
  let fixture: ComponentFixture<MotifDialog>;
  const activeModal = { close: vi.fn(), dismiss: vi.fn() };

  const champDecision = (): HTMLInputElement | null =>
    (fixture.nativeElement as HTMLElement).querySelector('[data-cy="decisionReintegration"]');

  beforeEach(() => {
    activeModal.close.mockClear();
    TestBed.configureTestingModule({ providers: [{ provide: NgbActiveModal, useValue: activeModal }] });
    TestBed.inject(FaIconLibrary).addIcons(faInfoCircle);
    fixture = TestBed.createComponent(MotifDialog);
  });

  it('ne demande pas de décision par défaut', () => {
    fixture.detectChanges();

    expect(champDecision()).toBeNull();
  });

  it('rend la décision à part de l’observation', async () => {
    fixture.componentInstance.avecDecision = true;
    fixture.detectChanges();
    await fixture.whenStable();
    const champ = champDecision()!;
    champ.value = ' DEC-45 ';
    champ.dispatchEvent(new Event('input'));
    fixture.componentInstance.motif.set('Retour');

    fixture.componentInstance.valider();

    expect(activeModal.close).toHaveBeenCalledWith({ decision: 'DEC-45', motif: 'Retour' });
  });
});
