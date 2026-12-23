import { beforeEach, describe, expect, it, vi } from 'vitest';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute } from '@angular/router';

import { FaIconLibrary } from '@fortawesome/angular-fontawesome';
import { provideTranslateService } from '@ngx-translate/core';
import { Subject, of } from 'rxjs';

import { fontAwesomeIcons } from 'app/config/font-awesome-icons';
import { ConfirmService } from 'app/shared/confirm';

import { TypeSoinService } from '../service/type-soin.service';
import { ITypeSoin } from '../type-soin.model';

import { TypeSoinUpdate } from './type-soin-update';

describe('TypeSoin Management Update Component', () => {
  let comp: TypeSoinUpdate;
  let fixture: ComponentFixture<TypeSoinUpdate>;
  let activatedRoute: ActivatedRoute;
  let typeSoinService: TypeSoinService;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        { provide: ConfirmService, useValue: { confirmerEnregistrement: () => of(undefined) } },
        provideTranslateService(),
        provideHttpClientTesting(),
        { provide: ActivatedRoute, useValue: {} },
      ],
    });

    fixture = TestBed.createComponent(TypeSoinUpdate);
    activatedRoute = TestBed.inject(ActivatedRoute);
    typeSoinService = TestBed.inject(TypeSoinService);
    comp = fixture.componentInstance;
  });

  describe('enregistrer', () => {
    beforeEach(() => {
      TestBed.inject(FaIconLibrary).addIcons(...fontAwesomeIcons);
      vi.spyOn(typeSoinService, 'create').mockReturnValue(new Subject<ITypeSoin>());
      activatedRoute.data = of({ typeSoin: null });
      fixture.detectChanges();
    });

    it('révèle les erreurs sans rien envoyer quand la saisie est incomplète', () => {
      comp.enregistrer();
      fixture.detectChanges();

      const page = fixture.nativeElement as HTMLElement;
      expect(typeSoinService.create).not.toHaveBeenCalled();
      expect(page.querySelector('[data-cy="saisieIncomplete"]')).not.toBeNull();
      for (const champ of ['libelle', 'code']) {
        expect(page.querySelector(`#erreur_${champ}`)).not.toBeNull();
        expect(page.querySelector(`#field_${champ}`)?.getAttribute('aria-describedby')).toContain(`erreur_${champ}`);
      }
    });

    it('enregistre quand les champs obligatoires sont remplis', () => {
      comp.editForm.patchValue({ libelle: 'Soin de test', code: 'SOIN_TEST' });

      comp.enregistrer();

      expect(typeSoinService.create).toHaveBeenCalled();
      expect(comp.saisieIncomplete()).toBe(false);
    });
  });

  it('propose un code valide d’après le libellé, sans toucher à celui que l’agent a écrit', () => {
    comp.editForm.controls.libelle.setValue('Soins dentaires (œdème) & prothèses');
    comp.proposerCode();
    expect(comp.editForm.controls.code.value).toBe('SOINS_DENTAIRES_OEDEME_PROTHESES');
    expect(comp.editForm.controls.code.valid).toBe(true);

    comp.editForm.controls.code.setValue('DENT');
    comp.editForm.controls.code.markAsDirty();
    comp.proposerCode();
    expect(comp.editForm.controls.code.value).toBe('DENT');
  });
});
