import { beforeEach, describe, expect, it, vi } from 'vitest';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute } from '@angular/router';

import { FaIconLibrary } from '@fortawesome/angular-fontawesome';
import { provideTranslateService } from '@ngx-translate/core';
import { Subject, from, of } from 'rxjs';

import { fontAwesomeIcons } from 'app/config/font-awesome-icons';
import { ConfirmService } from 'app/shared/confirm';

import { UserManagementService } from '../service/user-management.service';
import { IUserManagement } from '../user-management.model';

import { UserManagementFormService } from './user-management-form.service';
import { UserManagementUpdate } from './user-management-update';

describe('UserManagement Management Update Component', () => {
  let comp: UserManagementUpdate;
  let fixture: ComponentFixture<UserManagementUpdate>;
  let activatedRoute: ActivatedRoute;
  let userManagementFormService: UserManagementFormService;
  let userManagementService: UserManagementService;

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

    fixture = TestBed.createComponent(UserManagementUpdate);
    activatedRoute = TestBed.inject(ActivatedRoute);
    userManagementFormService = TestBed.inject(UserManagementFormService);
    userManagementService = TestBed.inject(UserManagementService);

    comp = fixture.componentInstance;
  });

  describe('ngOnInit', () => {
    it('should update editForm', () => {
      const userManagement: IUserManagement = { login: 'Anya.Schiller33' };

      activatedRoute.data = of({ userManagement });
      comp.ngOnInit();

      expect(comp.userManagement).toEqual(userManagement);
    });
  });

  describe('save', () => {
    it('should call update service on save for existing entity', () => {
      // GIVEN
      const saveSubject = new Subject<IUserManagement>();
      const userManagement = { login: 'Ozella.Kertzmann' };
      vi.spyOn(userManagementFormService, 'getUserManagement').mockReturnValue(userManagement);
      vi.spyOn(userManagementService, 'update').mockReturnValue(saveSubject);
      vi.spyOn(comp, 'previousState');
      activatedRoute.data = of({ userManagement });
      comp.ngOnInit();
      // Hors administration, la région est obligatoire : sans elle, l'enregistrement est bloqué.
      comp.editForm.controls.region.setValue({ id: 1, nom: 'Niamey' });

      // WHEN
      comp.save();
      expect(comp.isSaving()).toEqual(true);
      saveSubject.next(userManagement);
      saveSubject.complete();

      // THEN
      expect(userManagementFormService.getUserManagement).toHaveBeenCalled();
      expect(comp.previousState).toHaveBeenCalled();
      expect(userManagementService.update).toHaveBeenCalledWith(expect.objectContaining(userManagement));
      expect(comp.isSaving()).toEqual(false);
    });

    it('should call create service on save for new entity', () => {
      // GIVEN
      const saveSubject = new Subject<IUserManagement>();
      const userManagement = { login: 'Ozella.Kertzmann' };
      vi.spyOn(userManagementFormService, 'getUserManagement').mockReturnValue({ id: null, login: null });
      vi.spyOn(userManagementService, 'create').mockReturnValue(saveSubject);
      vi.spyOn(comp, 'previousState');
      activatedRoute.data = of({ userManagement: null });
      comp.ngOnInit();
      // Hors administration, la région est obligatoire : sans elle, l'enregistrement est bloqué.
      comp.editForm.controls.region.setValue({ id: 1, nom: 'Niamey' });

      // WHEN
      comp.save();
      expect(comp.isSaving()).toEqual(true);
      saveSubject.next(userManagement);
      saveSubject.complete();

      // THEN
      expect(userManagementFormService.getUserManagement).toHaveBeenCalled();
      expect(userManagementService.create).toHaveBeenCalled();
      expect(comp.isSaving()).toEqual(false);
      expect(comp.previousState).toHaveBeenCalled();
    });

    it('should set isSaving to false on error', () => {
      // GIVEN
      const saveSubject = new Subject<IUserManagement>();
      const userManagement = { id: 123, login: 'Ozella.Kertzmann' };
      vi.spyOn(userManagementService, 'update').mockReturnValue(saveSubject);
      vi.spyOn(comp, 'previousState');
      activatedRoute.data = of({ userManagement });
      comp.ngOnInit();
      // Hors administration, la région est obligatoire : sans elle, l'enregistrement est bloqué.
      comp.editForm.controls.region.setValue({ id: 1, nom: 'Niamey' });

      // WHEN
      comp.save();
      expect(comp.isSaving()).toEqual(true);
      saveSubject.error('This is an error!');

      // THEN
      expect(userManagementService.update).toHaveBeenCalled();
      expect(comp.isSaving()).toEqual(false);
      expect(comp.previousState).not.toHaveBeenCalled();
    });

    it('should not save a non-admin account without a region', () => {
      // GIVEN
      vi.spyOn(userManagementService, 'create');
      activatedRoute.data = of({ userManagement: null });
      comp.ngOnInit();

      // WHEN
      comp.save();

      // THEN
      expect(comp.regionManquante()).toEqual(true);
      expect(userManagementService.create).not.toHaveBeenCalled();
    });

    it('should not require a region for an administrator', () => {
      // GIVEN
      activatedRoute.data = of({ userManagement: null });
      comp.ngOnInit();

      // WHEN
      comp.editForm.controls.profil.setValue({ id: 1, nom: 'Administrateur', authorities: ['ROLE_ADMIN'] });

      // THEN
      expect(comp.estAdministrateur()).toEqual(true);
      expect(comp.regionManquante()).toEqual(false);
    });
  });

  describe('enregistrer', () => {
    beforeEach(() => {
      TestBed.inject(FaIconLibrary).addIcons(...fontAwesomeIcons);
      vi.spyOn(userManagementService, 'create').mockReturnValue(new Subject<IUserManagement>());
      activatedRoute.data = of({ userManagement: null });
      fixture.detectChanges();
    });

    it('révèle les erreurs sans rien envoyer quand la saisie est incomplète', () => {
      comp.enregistrer();
      fixture.detectChanges();

      const page = fixture.nativeElement as HTMLElement;
      expect(userManagementService.create).not.toHaveBeenCalled();
      expect(page.querySelector('[data-cy="saisieIncomplete"]')).not.toBeNull();
      for (const champ of ['login', 'profil', 'region']) {
        expect(page.querySelector(`#erreur_${champ}`)).not.toBeNull();
        expect(page.querySelector(`#field_${champ}`)?.getAttribute('aria-describedby')).toContain(`erreur_${champ}`);
      }
    });

    it('enregistre quand les champs obligatoires sont remplis', () => {
      comp.editForm.patchValue({ login: 'compte.test', profil: { id: 1, nom: 'Test' }, region: { id: 1, nom: 'Région A' } });

      comp.enregistrer();

      expect(userManagementService.create).toHaveBeenCalled();
      expect(comp.saisieIncomplete()).toBe(false);
    });
  });
});
