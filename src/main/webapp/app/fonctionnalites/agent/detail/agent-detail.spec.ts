import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';

import { FaIconLibrary } from '@fortawesome/angular-fontawesome';
import { NgbModal, NgbModalRef } from '@ng-bootstrap/ng-bootstrap/modal';
import { provideTranslateService } from '@ngx-translate/core';
import dayjs from 'dayjs/esm';
import { EMPTY, of } from 'rxjs';

import { fontAwesomeIcons } from 'app/config/font-awesome-icons';
import { AccountService } from 'app/core/auth';
import { IFinDroit, TypeFinDroit } from 'app/shared/fin-droit/fin-droit.model';
import { FinDroitService } from 'app/shared/fin-droit/fin-droit.service';
import { IAgent } from '../agent.model';

import { AgentDetail } from './agent-detail';

describe('Agent Management Detail Component', () => {
  let comp: AgentDetail;
  let fixture: ComponentFixture<AgentDetail>;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideTranslateService(),
        provideHttpClientTesting(),
        provideRouter(
          [
            {
              path: '**',
              loadComponent: () => import('./agent-detail').then(m => m.AgentDetail),
              resolve: { agent: () => of({ id: 25235 }) },
            },
          ],
          withComponentInputBinding(),
        ),
      ],
    });
    const library = TestBed.inject(FaIconLibrary);
    // L'ecran liste desormais les ayants droit de l'agent : il en porte les actions,
    // donc leurs icones.
    library.addIcons(...fontAwesomeIcons);
  });

  beforeEach(() => {
    fixture = TestBed.createComponent(AgentDetail);
    comp = fixture.componentInstance;
  });

  /**
   * L'ecran va chercher les ayants droit de l'agent des son affichage. Les specs ne portent pas
   * sur cette liste : on solde l'appel pour que `verify()` ne bute pas dessus.
   */
  afterEach(() => {
    const httpMock = TestBed.inject(HttpTestingController);
    httpMock.match(req => req.url.includes('ayant-droits')).forEach(req => req.flush([]));
  });

  describe('OnInit', () => {
    it('should load agent on init', async () => {
      const harness = await RouterTestingHarness.create();
      const instance = await harness.navigateByUrl('/', AgentDetail);

      // THEN
      expect(instance.agent()).toEqual(expect.objectContaining({ id: 25235 }));
    });
  });

  describe('Détaché à la CNSS', () => {
    const afficher = (agent: IAgent): void => {
      fixture.componentRef.setInput('agent', agent);
      fixture.detectChanges();
    };
    const causesProposees = (): string[] => {
      const dialogue = { componentInstance: { types: [] as TypeFinDroit[] }, closed: of() };
      vi.spyOn(TestBed.inject(NgbModal), 'open').mockReturnValue(dialogue as unknown as NgbModalRef);
      comp.deciderFinDroit();
      return dialogue.componentInstance.types.map(type => type.valeur);
    };

    it('ne propose pas le départ à la retraite, et le dit au titre', () => {
      afficher({ id: 1, statut: 'ACTIF', detache: true });

      expect((fixture.nativeElement as HTMLElement).querySelector('[data-cy="detacheAgent"]')).not.toBeNull();
      expect(causesProposees()).not.toContain('DEPART_RETRAITE');
      expect(causesProposees()).toContain('DECES');
    });

    it('propose le départ à la retraite à tout autre agent', () => {
      afficher({ id: 1, statut: 'ACTIF', detache: false });

      expect((fixture.nativeElement as HTMLElement).querySelector('[data-cy="detacheAgent"]')).toBeNull();
      expect(causesProposees()).toContain('DEPART_RETRAITE');
    });

    it('permet de réintégrer un détaché mis à la retraite par l’âge, et lui seul', () => {
      const retraite = { type: 'DEPART_RETRAITE', etat: 'APPLIQUEE', creePar: 'systeme' } as IFinDroit;
      afficher({ id: 1, statut: 'RETRAITE', detache: true });
      comp.finsDroit.set([retraite]);
      expect(comp.peutReintegrer()).toBe(true);

      afficher({ id: 1, statut: 'RETRAITE', detache: false });
      comp.finsDroit.set([retraite]);
      expect(comp.peutReintegrer()).toBe(false);
    });
  });

  describe('Réintégration', () => {
    const peutReintegrer = (statut: IAgent['statut'], finDroit: Partial<IFinDroit> | null): boolean => {
      fixture.componentRef.setInput('agent', { id: 1, statut });
      fixture.detectChanges();
      comp.finsDroit.set(finDroit ? [{ creePar: 'admin', ...finDroit } as IFinDroit] : []);
      return comp.peutReintegrer();
    };

    it.each([
      ['SUSPENDU', 'DISPONIBILITE'],
      ['SUSPENDU', 'DETACHEMENT'],
      ['RADIE', 'LICENCIEMENT'],
      ['RADIE', 'REVOCATION'],
      ['RADIE', 'DEMISSION'],
      ['RADIE', 'FIN_CONTRAT'],
      ['RADIE', 'AUTRE'],
      ['RETRAITE', 'DEPART_RETRAITE'],
      // Remis actif sans réintégration : la fin de droit est restée ouverte.
      ['ACTIF', 'DISPONIBILITE'],
    ] as const)('propose la réintégration : %s après %s', (statut, type) => {
      expect(peutReintegrer(statut, { type, etat: 'APPLIQUEE' })).toBe(true);
    });

    it('ne la propose ni après un décès, ni sans fin de droit appliquée à l’agent lui-même', () => {
      expect(peutReintegrer('DECEDE', { type: 'DECES', etat: 'APPLIQUEE' })).toBe(false);
      expect(peutReintegrer('ACTIF', { type: 'DISPONIBILITE', etat: 'PROGRAMMEE' })).toBe(false);
      expect(peutReintegrer('RADIE', { type: 'LICENCIEMENT', etat: 'LEVEE' })).toBe(false);
      expect(peutReintegrer('RADIE', { type: 'DIVORCE', etat: 'APPLIQUEE', ayantDroitId: 7 })).toBe(false);
      expect(peutReintegrer('SUSPENDU', null)).toBe(false);
    });

    it.each([
      ['SUSPENDU', 'DISPONIBILITE', 'restent utilisables'],
      ['RADIE', 'LICENCIEMENT', 'établir de nouvelles'],
    ] as const)('dit ce que deviennent les cartes : %s après %s', (statut, type, texte) => {
      peutReintegrer(statut, { type, etat: 'APPLIQUEE' });
      const dialogue = { componentInstance: { explication: '' }, closed: of() };
      vi.spyOn(TestBed.inject(NgbModal), 'open').mockReturnValue(dialogue as unknown as NgbModalRef);

      comp.reintegrer();

      expect(dialogue.componentInstance.explication).toContain(texte);
    });

    it('demande la décision de réintégration et l’envoie à part de l’observation', () => {
      peutReintegrer('SUSPENDU', { type: 'DETACHEMENT', etat: 'APPLIQUEE' });
      const dialogue = { componentInstance: { avecDecision: false }, closed: of({ decision: 'DEC-45', motif: 'Retour' }) };
      vi.spyOn(TestBed.inject(NgbModal), 'open').mockReturnValue(dialogue as unknown as NgbModalRef);
      const envoi = vi.spyOn(TestBed.inject(FinDroitService), 'reintegrerAgent').mockReturnValue(EMPTY);

      comp.reintegrer();

      expect(dialogue.componentInstance.avecDecision).toBe(true);
      expect(envoi).toHaveBeenCalledWith(1, 'DEC-45', 'Retour');
    });
  });

  describe('Né un 1er janvier', () => {
    const present = (repere: string): boolean => {
      fixture.detectChanges();
      return (fixture.nativeElement as HTMLElement).querySelector(`[data-cy="${repere}"]`) !== null;
    };

    it.each([
      { cas: 'né vers', date: '1965-01-01', neVers: true, vers: true, aPreciser: false },
      { cas: 'date exacte', date: '1965-01-01', neVers: false, vers: false, aPreciser: false },
      { cas: 'pas encore précisé', date: '1965-01-01', neVers: null, vers: false, aPreciser: true },
      { cas: 'autre date', date: '1965-03-12', neVers: null, vers: false, aPreciser: false },
    ])('$cas', ({ date, neVers, vers, aPreciser }) => {
      fixture.componentRef.setInput('agent', { id: 1, dateNaissance: dayjs(date), neVers });

      expect(present('neVersAgent')).toBe(vers);
      expect(present('naissanceAPreciser')).toBe(aPreciser);
    });
  });

  describe('Carte', () => {
    it('ne cherche que la carte de l’agent, pas celles de ses ayants droit', async () => {
      vi.spyOn(TestBed.inject(AccountService), 'hasAnyAuthority').mockImplementation(droits => droits.includes('ROLE_CARTE_CONSULTER'));
      const harness = await RouterTestingHarness.create();
      await harness.navigateByUrl('/', AgentDetail);

      const requetes = TestBed.inject(HttpTestingController).match(req => req.url.endsWith('api/carte-beneficiaires'));

      expect(requetes.length).toBeGreaterThan(0);
      for (const { request } of requetes) {
        expect(request.params.get('agentId.equals')).toBe('25235');
        expect(request.params.get('typeBeneficiaire.equals')).toBe('AGENT');
      }
    });
  });

  describe('PreviousState', () => {
    it('should navigate to previous state', () => {
      vi.spyOn(globalThis.history, 'back');
      comp.previousState();
      expect(globalThis.history.back).toHaveBeenCalled();
    });
  });
});
