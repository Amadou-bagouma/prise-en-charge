import { beforeEach, describe, expect, it, vi } from 'vitest';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute } from '@angular/router';

import { FaIconLibrary } from '@fortawesome/angular-fontawesome';
import { provideTranslateService } from '@ngx-translate/core';
import { Subject, from, of } from 'rxjs';

import { fontAwesomeIcons } from 'app/config/font-awesome-icons';
import { ConfirmService } from 'app/shared/confirm';

import { IAuthority } from '../authority.model';
import { AuthorityService } from '../service/authority.service';

import { AuthorityFormService } from './authority-form.service';
import { AuthorityUpdate } from './authority-update';

describe('Authority Management Update Component', () => {
  let comp: AuthorityUpdate;
  let fixture: ComponentFixture<AuthorityUpdate>;
  let activatedRoute: ActivatedRoute;
  let authorityFormService: AuthorityFormService;
  let authorityService: AuthorityService;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        // La confirmation est une exigence d'interface : ici elle répond « oui » d'office,
        // pour que le spec teste l'enregistrement et non le dialogue.
        { provide: ConfirmService, useValue: { confirmer: () => of(undefined), confirmerEnregistrement: () => of(undefined) } },
        provideTranslateService(),
        provideHttpClientTesting(),
        {
          provide: ActivatedRoute,
          useValue: {
            params: from([{}]),
          },
        },
      ],
    });

    fixture = TestBed.createComponent(AuthorityUpdate);
    activatedRoute = TestBed.inject(ActivatedRoute);
    authorityFormService = TestBed.inject(AuthorityFormService);
    authorityService = TestBed.inject(AuthorityService);

    comp = fixture.componentInstance;
  });

  describe('ngOnInit', () => {
    it('should update editForm', () => {
      const authority: IAuthority = { name: 'c56c1cf7-aca8-48fe-ad81-eeebbf872cb1' };

      activatedRoute.data = of({ authority });
      comp.ngOnInit();

      expect(comp.authority).toEqual(authority);
    });
  });

  describe('save', () => {
    it('should call create service on save for new entity', () => {
      // GIVEN
      const saveSubject = new Subject<IAuthority>();
      const authority = { name: '572a7ecc-bf76-43f4-8026-46b42fba586d' };
      vi.spyOn(authorityFormService, 'getAuthority').mockReturnValue({ name: null });
      vi.spyOn(authorityService, 'create').mockReturnValue(saveSubject);
      vi.spyOn(comp, 'previousState');
      activatedRoute.data = of({ authority: null });
      comp.ngOnInit();

      // WHEN
      comp.save();
      expect(comp.isSaving()).toEqual(true);
      saveSubject.next(authority);
      saveSubject.complete();

      // THEN
      expect(authorityFormService.getAuthority).toHaveBeenCalled();
      expect(authorityService.create).toHaveBeenCalled();
      expect(comp.isSaving()).toEqual(false);
      expect(comp.previousState).toHaveBeenCalled();
    });
  });

  describe('enregistrer', () => {
    beforeEach(() => {
      TestBed.inject(FaIconLibrary).addIcons(...fontAwesomeIcons);
      vi.spyOn(authorityService, 'create').mockReturnValue(new Subject<IAuthority>());
      activatedRoute.data = of({ authority: null });
      fixture.detectChanges();
    });

    it('révèle les erreurs sans rien envoyer quand la saisie est incomplète', () => {
      comp.enregistrer();
      fixture.detectChanges();

      const page = fixture.nativeElement as HTMLElement;
      expect(authorityService.create).not.toHaveBeenCalled();
      expect(page.querySelector('[data-cy="saisieIncomplete"]')).not.toBeNull();
      for (const champ of ['name']) {
        expect(page.querySelector(`#erreur_${champ}`)).not.toBeNull();
        expect(page.querySelector(`#field_${champ}`)?.getAttribute('aria-describedby')).toContain(`erreur_${champ}`);
      }
    });

    it('enregistre quand les champs obligatoires sont remplis', () => {
      comp.editForm.patchValue({ name: 'ROLE_TEST' });

      comp.enregistrer();

      expect(authorityService.create).toHaveBeenCalled();
      expect(comp.saisieIncomplete()).toBe(false);
    });
  });
});
