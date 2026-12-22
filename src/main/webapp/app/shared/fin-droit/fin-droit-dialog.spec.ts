import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { FaIconLibrary } from '@fortawesome/angular-fontawesome';
import { NgbActiveModal } from '@ng-bootstrap/ng-bootstrap/modal';
import { provideTranslateService } from '@ngx-translate/core';
import dayjs from 'dayjs/esm';

import { fontAwesomeIcons } from 'app/config/font-awesome-icons';

import { FinDroitDialog } from './fin-droit-dialog';
import { TYPES_FIN_DROIT_AGENT } from './fin-droit.model';

describe('FinDroitDialog', () => {
  let fixture: ComponentFixture<FinDroitDialog>;
  let comp: FinDroitDialog;
  const fenetre = { close: vi.fn(), dismiss: vi.fn() };
  const texte = (): string => {
    fixture.detectChanges();
    return (fixture.nativeElement as HTMLElement).textContent;
  };

  beforeEach(() => {
    fenetre.close.mockReset();
    TestBed.configureTestingModule({ providers: [provideTranslateService(), { provide: NgbActiveModal, useValue: fenetre }] });
    TestBed.inject(FaIconLibrary).addIcons(...fontAwesomeIcons);
    fixture = TestBed.createComponent(FinDroitDialog);
    comp = fixture.componentInstance;
    comp.types = TYPES_FIN_DROIT_AGENT;
    fixture.detectChanges();
  });

  it('dit ce qui manque au lieu de rester muet', () => {
    expect(texte()).not.toContain('Choisissez la cause');

    comp.valider();

    expect(texte()).toContain('Choisissez la cause');
    expect(fenetre.close).not.toHaveBeenCalled();
  });

  it('exige une observation quand la cause est « Autre »', () => {
    comp.type.set('AUTRE');
    comp.valider();
    expect(texte()).toContain('Précisez la cause');

    comp.observation.set('Mutation');
    comp.valider();
    expect(fenetre.close).toHaveBeenCalledWith(expect.objectContaining({ type: 'AUTRE', observation: 'Mutation' }));
  });

  it('distingue une décision immédiate d’une décision programmée', () => {
    comp.type.set('DEMISSION');
    expect(texte()).toContain('Appliquer la fin de droit');

    comp.dateEffet.set(dayjs().add(10, 'day'));
    expect(texte()).toContain('Programmer la fin de droit');
    expect(texte()).toContain('annulable');
  });
});
