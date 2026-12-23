import { beforeEach, describe, expect, it, vi } from 'vitest';
import { HttpResponse } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, Router, provideRouter } from '@angular/router';

import { FaIconLibrary } from '@fortawesome/angular-fontawesome';
import { faBan, faInfoCircle, faSave, faSync, faTriangleExclamation } from '@fortawesome/free-solid-svg-icons';
import { provideTranslateService } from '@ngx-translate/core';
import { Subject, from, of } from 'rxjs';

import { IAgent } from 'app/fonctionnalites/agent/agent.model';
import { AgentService } from 'app/fonctionnalites/agent/service/agent.service';
import { IAyantDroit } from 'app/fonctionnalites/ayant-droit/ayant-droit.model';
import { AyantDroitService } from 'app/fonctionnalites/ayant-droit/service/ayant-droit.service';
import { IEtablissementSante } from 'app/fonctionnalites/etablissement-sante/etablissement-sante.model';
import { EtablissementSanteService } from 'app/fonctionnalites/etablissement-sante/service/etablissement-sante.service';
import { UserService } from 'app/fonctionnalites/user/service/user.service';
import { IUser } from 'app/fonctionnalites/user/user.model';
import { ConfirmService } from 'app/shared/confirm';

import { IDemandePriseEnCharge } from '../demande-prise-en-charge.model';
import { DemandePriseEnChargeService } from '../service/demande-prise-en-charge.service';

import { DemandePriseEnChargeFormService } from './demande-prise-en-charge-form.service';
import { DemandePriseEnChargeUpdate } from './demande-prise-en-charge-update';

describe('DemandePriseEnCharge Management Update Component', () => {
  let comp: DemandePriseEnChargeUpdate;
  let fixture: ComponentFixture<DemandePriseEnChargeUpdate>;
  let activatedRoute: ActivatedRoute;
  let demandePriseEnChargeFormService: DemandePriseEnChargeFormService;
  let demandePriseEnChargeService: DemandePriseEnChargeService;
  let agentService: AgentService;
  let ayantDroitService: AyantDroitService;
  let etablissementSanteService: EtablissementSanteService;
  let userService: UserService;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        // La confirmation est une exigence d'interface : ici elle répond « oui » d'office,
        // pour que le spec teste l'enregistrement et non le dialogue.
        { provide: ConfirmService, useValue: { confirmer: () => of(undefined), confirmerEnregistrement: () => of(undefined) } },
        provideTranslateService(),
        provideHttpClientTesting(),
        provideRouter([]),
        {
          provide: ActivatedRoute,
          useValue: {
            params: from([{}]),
          },
        },
      ],
    });

    fixture = TestBed.createComponent(DemandePriseEnChargeUpdate);
    activatedRoute = TestBed.inject(ActivatedRoute);
    demandePriseEnChargeFormService = TestBed.inject(DemandePriseEnChargeFormService);
    demandePriseEnChargeService = TestBed.inject(DemandePriseEnChargeService);
    agentService = TestBed.inject(AgentService);
    ayantDroitService = TestBed.inject(AyantDroitService);
    etablissementSanteService = TestBed.inject(EtablissementSanteService);
    userService = TestBed.inject(UserService);

    comp = fixture.componentInstance;
  });

  describe('ngOnInit', () => {
    it('should call Agent query and add missing value', () => {
      const demandePriseEnCharge: IDemandePriseEnCharge = { id: 19327 };
      const agent: IAgent = { id: 25235 };
      demandePriseEnCharge.agent = agent;

      const agentCollection: IAgent[] = [{ id: 25235 }];
      vi.spyOn(agentService, 'query').mockReturnValue(of(new HttpResponse({ body: agentCollection })));
      const additionalAgents = [agent];
      const expectedCollection: IAgent[] = [...additionalAgents, ...agentCollection];
      vi.spyOn(agentService, 'addAgentToCollectionIfMissing').mockReturnValue(expectedCollection);

      activatedRoute.data = of({ demandePriseEnCharge });
      comp.ngOnInit();

      expect(agentService.query).toHaveBeenCalled();
      expect(agentService.addAgentToCollectionIfMissing).toHaveBeenCalledWith(
        agentCollection,
        ...additionalAgents.map(i => expect.objectContaining(i) as typeof i),
      );
      expect(comp.agentsSharedCollection()).toEqual(expectedCollection);
    });

    it("ne propose aucun ayant droit tant que le beneficiaire est l'agent lui-meme", () => {
      const demandePriseEnCharge: IDemandePriseEnCharge = { id: 19327, typeBeneficiaire: 'AGENT', agent: { id: 25235 } };
      vi.spyOn(ayantDroitService, 'query').mockReturnValue(of(new HttpResponse({ body: [] })));

      activatedRoute.data = of({ demandePriseEnCharge });
      comp.ngOnInit();

      expect(comp.beneficiaireEstAyantDroit()).toBe(false);
      expect(comp.ayantDroitsSharedCollection()).toEqual([]);
      expect(ayantDroitService.query).not.toHaveBeenCalled();
    });

    it("ne propose que les ayants droit de l'agent retenu", () => {
      const agent: IAgent = { id: 25235 };
      const ayantDroit: IAyantDroit = { id: 17970 };
      const demandePriseEnCharge: IDemandePriseEnCharge = { id: 19327, typeBeneficiaire: 'AYANT_DROIT', agent, ayantDroit };

      const ayantDroitCollection: IAyantDroit[] = [ayantDroit];
      vi.spyOn(ayantDroitService, 'query').mockReturnValue(of(new HttpResponse({ body: ayantDroitCollection })));
      vi.spyOn(ayantDroitService, 'addAyantDroitToCollectionIfMissing').mockReturnValue(ayantDroitCollection);

      activatedRoute.data = of({ demandePriseEnCharge });
      comp.ngOnInit();

      expect(comp.beneficiaireEstAyantDroit()).toBe(true);
      // La requete est bornee a l'agent : proposer tous les ayants droit de l'institution
      // permettrait d'ouvrir un dossier au nom d'un enfant rattache a quelqu'un d'autre.
      expect(ayantDroitService.query).toHaveBeenCalledWith(expect.objectContaining({ 'agentId.equals': agent.id }));
      expect(comp.ayantDroitsSharedCollection()).toEqual(ayantDroitCollection);
    });

    it('should call EtablissementSante query and add missing value', () => {
      const demandePriseEnCharge: IDemandePriseEnCharge = { id: 19327 };
      const etablissementSante: IEtablissementSante = { id: 2850 };
      demandePriseEnCharge.etablissementSante = etablissementSante;

      const etablissementSanteCollection: IEtablissementSante[] = [{ id: 2850 }];
      vi.spyOn(etablissementSanteService, 'query').mockReturnValue(of(new HttpResponse({ body: etablissementSanteCollection })));
      const additionalEtablissementSantes = [etablissementSante];
      const expectedCollection: IEtablissementSante[] = [...additionalEtablissementSantes, ...etablissementSanteCollection];
      vi.spyOn(etablissementSanteService, 'addEtablissementSanteToCollectionIfMissing').mockReturnValue(expectedCollection);

      activatedRoute.data = of({ demandePriseEnCharge });
      comp.ngOnInit();

      expect(etablissementSanteService.query).toHaveBeenCalled();
      expect(etablissementSanteService.addEtablissementSanteToCollectionIfMissing).toHaveBeenCalledWith(
        etablissementSanteCollection,
        ...additionalEtablissementSantes.map(i => expect.objectContaining(i) as typeof i),
      );
      expect(comp.etablissementSantesSharedCollection()).toEqual(expectedCollection);
    });

    it('should call User query and add missing value', () => {
      const demandePriseEnCharge: IDemandePriseEnCharge = { id: 19327 };
      const gestionnaireCreateur: IUser = { id: 3944 };
      demandePriseEnCharge.gestionnaireCreateur = gestionnaireCreateur;
      const assigneA: IUser = { id: 3944 };
      demandePriseEnCharge.assigneA = assigneA;

      const userCollection: IUser[] = [{ id: 3944 }];
      vi.spyOn(userService, 'query').mockReturnValue(of(new HttpResponse({ body: userCollection })));
      const additionalUsers = [gestionnaireCreateur, assigneA];
      const expectedCollection: IUser[] = [...additionalUsers, ...userCollection];
      vi.spyOn(userService, 'addUserToCollectionIfMissing').mockReturnValue(expectedCollection);

      activatedRoute.data = of({ demandePriseEnCharge });
      comp.ngOnInit();

      expect(userService.query).toHaveBeenCalled();
      expect(userService.addUserToCollectionIfMissing).toHaveBeenCalledWith(
        userCollection,
        ...additionalUsers.map(i => expect.objectContaining(i) as typeof i),
      );
      expect(comp.usersSharedCollection()).toEqual(expectedCollection);
    });

    it('should update editForm', () => {
      const demandePriseEnCharge: IDemandePriseEnCharge = { id: 19327 };
      const agent: IAgent = { id: 25235 };
      demandePriseEnCharge.agent = agent;
      const ayantDroit: IAyantDroit = { id: 17970 };
      demandePriseEnCharge.ayantDroit = ayantDroit;
      // Les types de soin viennent desormais du referentiel : ce sont des entites, pas des chaines.
      demandePriseEnCharge.typeSoins = [{ id: 1, code: 'CONSULTATIONS', libelle: 'Consultations' }];
      const etablissementSante: IEtablissementSante = { id: 2850 };
      demandePriseEnCharge.etablissementSante = etablissementSante;
      const gestionnaireCreateur: IUser = { id: 3944 };
      demandePriseEnCharge.gestionnaireCreateur = gestionnaireCreateur;
      const assigneA: IUser = { id: 3944 };
      demandePriseEnCharge.assigneA = assigneA;

      activatedRoute.data = of({ demandePriseEnCharge });
      comp.ngOnInit();

      expect(comp.agentsSharedCollection()).toContainEqual(agent);
      expect(comp.etablissementSantesSharedCollection()).toContainEqual(etablissementSante);
      expect(comp.usersSharedCollection()).toContainEqual(gestionnaireCreateur);
      expect(comp.usersSharedCollection()).toContainEqual(assigneA);
      expect(comp.demandePriseEnCharge).toEqual(demandePriseEnCharge);
    });
  });

  describe('save', () => {
    it('should call update service on save for existing entity', () => {
      // GIVEN
      const saveSubject = new Subject<IDemandePriseEnCharge>();
      const demandePriseEnCharge = { id: 17525 };
      vi.spyOn(demandePriseEnChargeFormService, 'getDemandePriseEnCharge').mockReturnValue(demandePriseEnCharge);
      vi.spyOn(demandePriseEnChargeService, 'update').mockReturnValue(saveSubject);
      vi.spyOn(comp, 'previousState');
      activatedRoute.data = of({ demandePriseEnCharge });
      comp.ngOnInit();

      // WHEN
      comp.save();
      expect(comp.isSaving()).toEqual(true);
      saveSubject.next(demandePriseEnCharge);
      saveSubject.complete();

      // THEN
      expect(demandePriseEnChargeFormService.getDemandePriseEnCharge).toHaveBeenCalled();
      expect(comp.previousState).toHaveBeenCalled();
      expect(demandePriseEnChargeService.update).toHaveBeenCalledWith(expect.objectContaining(demandePriseEnCharge));
      expect(comp.isSaving()).toEqual(false);
    });

    it('should call create service on save for new entity', () => {
      // GIVEN
      const saveSubject = new Subject<IDemandePriseEnCharge>();
      const demandePriseEnCharge = { id: 17525 };
      vi.spyOn(demandePriseEnChargeFormService, 'getDemandePriseEnCharge').mockReturnValue({ id: null });
      vi.spyOn(demandePriseEnChargeService, 'create').mockReturnValue(saveSubject);
      const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
      activatedRoute.data = of({ demandePriseEnCharge: null });
      comp.ngOnInit();

      // WHEN
      comp.save();
      expect(comp.isSaving()).toEqual(true);
      saveSubject.next(demandePriseEnCharge);
      saveSubject.complete();

      // THEN
      expect(demandePriseEnChargeFormService.getDemandePriseEnCharge).toHaveBeenCalled();
      expect(demandePriseEnChargeService.create).toHaveBeenCalled();
      expect(comp.isSaving()).toEqual(false);
      // La suite se passe sur la fiche : joindre les pièces, puis soumettre.
      expect(navigate).toHaveBeenCalledWith(['/demande-prise-en-charge', 17525, 'view'], { replaceUrl: true });
    });

    it('should set isSaving to false on error', () => {
      // GIVEN
      const saveSubject = new Subject<IDemandePriseEnCharge>();
      const demandePriseEnCharge = { id: 17525 };
      vi.spyOn(demandePriseEnChargeService, 'update').mockReturnValue(saveSubject);
      vi.spyOn(comp, 'previousState');
      activatedRoute.data = of({ demandePriseEnCharge });
      comp.ngOnInit();

      // WHEN
      comp.save();
      expect(comp.isSaving()).toEqual(true);
      saveSubject.error('This is an error!');

      // THEN
      expect(demandePriseEnChargeService.update).toHaveBeenCalled();
      expect(comp.isSaving()).toEqual(false);
      expect(comp.previousState).not.toHaveBeenCalled();
    });
  });

  describe('enregistrer', () => {
    beforeEach(() => {
      TestBed.inject(FaIconLibrary).addIcons(faBan, faInfoCircle, faSave, faSync, faTriangleExclamation);
      vi.spyOn(demandePriseEnChargeService, 'create').mockReturnValue(new Subject<IDemandePriseEnCharge>());
      activatedRoute.data = of({ demandePriseEnCharge: null });
    });

    it('révèle les erreurs sans rien envoyer quand la saisie est incomplète', () => {
      fixture.detectChanges();

      comp.enregistrer();
      fixture.detectChanges();

      const page = fixture.nativeElement as HTMLElement;
      expect(demandePriseEnChargeService.create).not.toHaveBeenCalled();
      expect(page.querySelector('[data-cy="saisieIncomplete"]')).not.toBeNull();
      for (const champ of ['typeBeneficiaire', 'agent', 'typeSoins']) {
        expect(page.querySelector(`#erreur_${champ}`)).not.toBeNull();
      }
      expect(page.querySelector('#field_agent')?.getAttribute('aria-describedby')).toBe('erreur_agent');
      expect(comp.editForm.controls.priorite.value).toBe('NORMALE');
    });

    it('enregistre quand les champs obligatoires sont remplis', () => {
      fixture.detectChanges();
      comp.editForm.patchValue({
        typeBeneficiaire: 'AGENT',
        agent: { id: 25235 },
        priorite: 'NORMALE',
        typeSoins: [{ id: 1, code: 'CONSULTATIONS', libelle: 'Consultations' }],
      });

      comp.enregistrer();
      fixture.detectChanges();

      expect(demandePriseEnChargeService.create).toHaveBeenCalled();
      expect((fixture.nativeElement as HTMLElement).querySelector('[data-cy="saisieIncomplete"]')).toBeNull();
    });
  });

  it('annonce les pièces exigées par les soins cochés, sans les répéter', () => {
    comp.toggleTypeSoin({ id: 1, piecesRequises: ['Ordonnance', 'Devis'] }, true);
    comp.toggleTypeSoin({ id: 2, piecesRequises: ['Ordonnance'] }, true);

    expect(comp.piecesAPrevoir()).toEqual(['Ordonnance', 'Devis']);
  });

  describe('Compare relationships', () => {
    describe('compareAgent', () => {
      it('should forward to agentService', () => {
        const entity = { id: 25235 };
        const entity2 = { id: 18913 };
        vi.spyOn(agentService, 'compareAgent');
        comp.compareAgent(entity, entity2);
        expect(agentService.compareAgent).toHaveBeenCalledWith(entity, entity2);
      });
    });

    describe('compareAyantDroit', () => {
      it('should forward to ayantDroitService', () => {
        const entity = { id: 17970 };
        const entity2 = { id: 27188 };
        vi.spyOn(ayantDroitService, 'compareAyantDroit');
        comp.compareAyantDroit(entity, entity2);
        expect(ayantDroitService.compareAyantDroit).toHaveBeenCalledWith(entity, entity2);
      });
    });

    describe('compareEtablissementSante', () => {
      it('should forward to etablissementSanteService', () => {
        const entity = { id: 2850 };
        const entity2 = { id: 20730 };
        vi.spyOn(etablissementSanteService, 'compareEtablissementSante');
        comp.compareEtablissementSante(entity, entity2);
        expect(etablissementSanteService.compareEtablissementSante).toHaveBeenCalledWith(entity, entity2);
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
});
