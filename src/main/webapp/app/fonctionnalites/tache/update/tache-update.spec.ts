import { beforeEach, describe, expect, it, vi } from 'vitest';
import { HttpResponse } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute } from '@angular/router';

import { FaIconLibrary } from '@fortawesome/angular-fontawesome';
import { provideTranslateService } from '@ngx-translate/core';
import { Subject, from, of } from 'rxjs';

import { IDemandePriseEnCharge } from 'app/fonctionnalites/demande-prise-en-charge/demande-prise-en-charge.model';
import { DemandePriseEnChargeService } from 'app/fonctionnalites/demande-prise-en-charge/service/demande-prise-en-charge.service';
import { UserService } from 'app/fonctionnalites/user/service/user.service';
import { IUser } from 'app/fonctionnalites/user/user.model';
import { fontAwesomeIcons } from 'app/config/font-awesome-icons';
import { ConfirmService } from 'app/shared/confirm';

import { TacheService } from '../service/tache.service';
import { ITache } from '../tache.model';

import { TacheFormService } from './tache-form.service';
import { TacheUpdate } from './tache-update';

describe('Tache Management Update Component', () => {
  let comp: TacheUpdate;
  let fixture: ComponentFixture<TacheUpdate>;
  let activatedRoute: ActivatedRoute;
  let tacheFormService: TacheFormService;
  let tacheService: TacheService;
  let demandePriseEnChargeService: DemandePriseEnChargeService;
  let userService: UserService;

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

    fixture = TestBed.createComponent(TacheUpdate);
    activatedRoute = TestBed.inject(ActivatedRoute);
    tacheFormService = TestBed.inject(TacheFormService);
    tacheService = TestBed.inject(TacheService);
    demandePriseEnChargeService = TestBed.inject(DemandePriseEnChargeService);
    userService = TestBed.inject(UserService);

    comp = fixture.componentInstance;
  });

  describe('ngOnInit', () => {
    it('should call DemandePriseEnCharge query and add missing value', () => {
      const tache: ITache = { id: 26209 };
      const demande: IDemandePriseEnCharge = { id: 17525 };
      tache.demande = demande;

      const demandePriseEnChargeCollection: IDemandePriseEnCharge[] = [{ id: 17525 }];
      vi.spyOn(demandePriseEnChargeService, 'query').mockReturnValue(of(new HttpResponse({ body: demandePriseEnChargeCollection })));
      const additionalDemandePriseEnCharges = [demande];
      const expectedCollection: IDemandePriseEnCharge[] = [...additionalDemandePriseEnCharges, ...demandePriseEnChargeCollection];
      vi.spyOn(demandePriseEnChargeService, 'addDemandePriseEnChargeToCollectionIfMissing').mockReturnValue(expectedCollection);

      activatedRoute.data = of({ tache });
      comp.ngOnInit();

      expect(demandePriseEnChargeService.query).toHaveBeenCalled();
      expect(demandePriseEnChargeService.addDemandePriseEnChargeToCollectionIfMissing).toHaveBeenCalledWith(
        demandePriseEnChargeCollection,
        ...additionalDemandePriseEnCharges.map(i => expect.objectContaining(i) as typeof i),
      );
      expect(comp.demandePriseEnChargesSharedCollection()).toEqual(expectedCollection);
    });

    it('should call User query and add missing value', () => {
      const tache: ITache = { id: 26209 };
      const utilisateur: IUser = { id: 3944 };
      tache.utilisateur = utilisateur;

      const userCollection: IUser[] = [{ id: 3944 }];
      vi.spyOn(userService, 'query').mockReturnValue(of(new HttpResponse({ body: userCollection })));
      const additionalUsers = [utilisateur];
      const expectedCollection: IUser[] = [...additionalUsers, ...userCollection];
      vi.spyOn(userService, 'addUserToCollectionIfMissing').mockReturnValue(expectedCollection);

      activatedRoute.data = of({ tache });
      comp.ngOnInit();

      expect(userService.query).toHaveBeenCalled();
      expect(userService.addUserToCollectionIfMissing).toHaveBeenCalledWith(
        userCollection,
        ...additionalUsers.map(i => expect.objectContaining(i) as typeof i),
      );
      expect(comp.usersSharedCollection()).toEqual(expectedCollection);
    });

    it('should update editForm', () => {
      const tache: ITache = { id: 26209 };
      const demande: IDemandePriseEnCharge = { id: 17525 };
      tache.demande = demande;
      const utilisateur: IUser = { id: 3944 };
      tache.utilisateur = utilisateur;

      activatedRoute.data = of({ tache });
      comp.ngOnInit();

      expect(comp.demandePriseEnChargesSharedCollection()).toContainEqual(demande);
      expect(comp.usersSharedCollection()).toContainEqual(utilisateur);
      expect(comp.tache).toEqual(tache);
    });
  });

  describe('save', () => {
    it('should call update service on save for existing entity', () => {
      // GIVEN
      const saveSubject = new Subject<ITache>();
      const tache = { id: 18006 };
      vi.spyOn(tacheFormService, 'getTache').mockReturnValue(tache);
      vi.spyOn(tacheService, 'update').mockReturnValue(saveSubject);
      vi.spyOn(comp, 'previousState');
      activatedRoute.data = of({ tache });
      comp.ngOnInit();

      // WHEN
      comp.save();
      expect(comp.isSaving()).toEqual(true);
      saveSubject.next(tache);
      saveSubject.complete();

      // THEN
      expect(tacheFormService.getTache).toHaveBeenCalled();
      expect(comp.previousState).toHaveBeenCalled();
      expect(tacheService.update).toHaveBeenCalledWith(expect.objectContaining(tache));
      expect(comp.isSaving()).toEqual(false);
    });

    it('should call create service on save for new entity', () => {
      // GIVEN
      const saveSubject = new Subject<ITache>();
      const tache = { id: 18006 };
      vi.spyOn(tacheFormService, 'getTache').mockReturnValue({ id: null });
      vi.spyOn(tacheService, 'create').mockReturnValue(saveSubject);
      vi.spyOn(comp, 'previousState');
      activatedRoute.data = of({ tache: null });
      comp.ngOnInit();

      // WHEN
      comp.save();
      expect(comp.isSaving()).toEqual(true);
      saveSubject.next(tache);
      saveSubject.complete();

      // THEN
      expect(tacheFormService.getTache).toHaveBeenCalled();
      expect(tacheService.create).toHaveBeenCalled();
      expect(comp.isSaving()).toEqual(false);
      expect(comp.previousState).toHaveBeenCalled();
    });

    it('should set isSaving to false on error', () => {
      // GIVEN
      const saveSubject = new Subject<ITache>();
      const tache = { id: 18006 };
      vi.spyOn(tacheService, 'update').mockReturnValue(saveSubject);
      vi.spyOn(comp, 'previousState');
      activatedRoute.data = of({ tache });
      comp.ngOnInit();

      // WHEN
      comp.save();
      expect(comp.isSaving()).toEqual(true);
      saveSubject.error('This is an error!');

      // THEN
      expect(tacheService.update).toHaveBeenCalled();
      expect(comp.isSaving()).toEqual(false);
      expect(comp.previousState).not.toHaveBeenCalled();
    });
  });

  describe('Compare relationships', () => {
    describe('compareDemandePriseEnCharge', () => {
      it('should forward to demandePriseEnChargeService', () => {
        const entity = { id: 17525 };
        const entity2 = { id: 19327 };
        vi.spyOn(demandePriseEnChargeService, 'compareDemandePriseEnCharge');
        comp.compareDemandePriseEnCharge(entity, entity2);
        expect(demandePriseEnChargeService.compareDemandePriseEnCharge).toHaveBeenCalledWith(entity, entity2);
      });
    });

    describe('compareUser', () => {
      it('should forward to userService', () => {
        const entity = { id: 3944 };
        const entity2 = { id: 6275 };
        vi.spyOn(userService, 'compareUser');
        comp.compareUser(entity, entity2);
        expect(userService.compareUser).toHaveBeenCalledWith(entity, entity2);
      });
    });
  });

  describe('enregistrer', () => {
    beforeEach(() => {
      TestBed.inject(FaIconLibrary).addIcons(...fontAwesomeIcons);
      vi.spyOn(tacheService, 'create').mockReturnValue(new Subject<ITache>());
      activatedRoute.data = of({ tache: null });
      fixture.detectChanges();
    });

    it('révèle les erreurs sans rien envoyer quand la saisie est incomplète', () => {
      comp.enregistrer();
      fixture.detectChanges();

      const page = fixture.nativeElement as HTMLElement;
      expect(tacheService.create).not.toHaveBeenCalled();
      expect(page.querySelector('[data-cy="saisieIncomplete"]')).not.toBeNull();
      for (const champ of ['titre', 'demande', 'droitRequis', 'statut', 'priorite']) {
        expect(page.querySelector(`#erreur_${champ}`)).not.toBeNull();
        expect(page.querySelector(`#field_${champ}`)?.getAttribute('aria-describedby')).toContain(`erreur_${champ}`);
      }
    });

    it('enregistre quand les champs obligatoires sont remplis', () => {
      comp.editForm.patchValue({ titre: 'Titre', demande: { id: 1 }, droitRequis: 'ROLE_TEST', statut: 'A_FAIRE', priorite: 'NORMALE' });

      comp.enregistrer();

      expect(tacheService.create).toHaveBeenCalledWith(expect.objectContaining({ dateTerminaison: null }));
      expect(comp.saisieIncomplete()).toBe(false);
    });
  });
});
