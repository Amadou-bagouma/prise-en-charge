import { beforeEach, describe, expect, it, vi } from 'vitest';
import { HttpHeaders, HttpResponse } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, Router, convertToParamMap, provideRouter } from '@angular/router';

import { FaIconLibrary } from '@fortawesome/angular-fontawesome';
import { provideTranslateService } from '@ngx-translate/core';
import dayjs from 'dayjs/esm';
import { NEVER, Subject, of, throwError } from 'rxjs';

import { fontAwesomeIcons } from 'app/config/font-awesome-icons';
import { AccountService } from 'app/core/auth';
import { IFinDroit } from 'app/shared/fin-droit/fin-droit.model';
import { FinDroitService } from 'app/shared/fin-droit/fin-droit.service';
import { Action } from 'app/shared/jhipster/actions.constants';

import { FinsDroit } from './fins-droit';

const retraite = (jours: number): IFinDroit => ({
  id: 1,
  type: 'DEPART_RETRAITE',
  libelleType: 'Départ à la retraite',
  etat: 'PROGRAMMEE',
  dateEffet: dayjs().startOf('day').add(jours, 'day'),
  agentId: 5,
  agentMatricule: '3064',
  agentNom: 'GARBA',
  agentPrenom: 'Aïchatou',
});
const limiteAge: IFinDroit = {
  ...retraite(40),
  id: null,
  type: 'LIMITE_AGE',
  libelleType: 'Limite d’âge atteinte',
  etat: null,
  agentNom: 'SOULEY',
  agentPrenom: 'Hadiza',
  ayantDroitId: 9,
  ayantDroitNom: 'SOULEY',
  ayantDroitPrenom: 'Rahila',
};

describe('FinsDroit', () => {
  let fixture: ComponentFixture<FinsDroit>;
  let droits: string[];
  const service = { aVenir: vi.fn(), lister: vi.fn() };
  const trouver = (cy: string): HTMLElement | null => (fixture.nativeElement as HTMLElement).querySelector(`[data-cy="${cy}"]`);
  const lignes = (): number => (fixture.nativeElement as HTMLElement).querySelectorAll('[data-cy="ligneAVenir"]').length;
  const ouvrir = (adresse: Record<string, string> = {}): void => {
    TestBed.overrideProvider(ActivatedRoute, { useValue: { snapshot: { queryParamMap: convertToParamMap(adresse) } } });
    TestBed.inject(FaIconLibrary).addIcons(...fontAwesomeIcons);
    vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    fixture = TestBed.createComponent(FinsDroit);
    fixture.detectChanges();
  };

  beforeEach(() => {
    droits = [Action.AGENT_CONSULTER, Action.AYANT_DROIT_CONSULTER];
    service.aVenir.mockReset().mockReturnValue(of([retraite(3), limiteAge]));
    service.lister
      .mockReset()
      .mockReturnValue(of(new HttpResponse({ body: [retraite(-3)], headers: new HttpHeaders({ 'X-Total-Count': '41' }) })));
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideTranslateService(),
        ActivatedRoute,
        { provide: FinDroitService, useValue: service },
        { provide: AccountService, useValue: { hasAnyAuthority: (requis: string[]) => requis.some(r => droits.includes(r)) } },
      ],
    });
  });

  it('signale ce qui prend effet dans la semaine', () => {
    ouvrir();

    expect(lignes()).toBe(2);
    expect(trouver('imminentes')?.textContent).toContain('1 prend effet');
    expect(trouver('ligneAVenir')?.textContent).toContain('Dans 3 jours');
  });

  it('filtre par nature et par nom, sans tenir compte des accents', () => {
    ouvrir();
    trouver('natureAUTOMATIQUES')?.click();
    fixture.detectChanges();
    expect(trouver('ligneAVenir')?.textContent).toContain('SOULEY Rahila');

    fixture.componentInstance.recherche.set('aichatou');
    fixture.detectChanges();
    expect(lignes()).toBe(0);

    trouver('effacerFiltres')?.click();
    fixture.detectChanges();
    expect(lignes()).toBe(2);
  });

  it('dit qu’un chargement a échoué au lieu d’annoncer une liste vide', () => {
    service.aVenir.mockReturnValueOnce(throwError(() => new Error('panne')));
    ouvrir();
    expect(trouver('echecFinsDroit')).not.toBeNull();
    expect(trouver('aucuneFinDroitAVenir')).toBeNull();

    trouver('reessayer')?.click();
    fixture.detectChanges();
    expect(lignes()).toBe(2);
  });

  it('ignore la réponse d’une période que l’on a quittée', () => {
    const lente = new Subject<IFinDroit[]>();
    service.aVenir.mockReturnValueOnce(lente);
    ouvrir();
    trouver('horizon30')?.click();
    lente.next([]);
    fixture.detectChanges();

    expect(service.aVenir).toHaveBeenLastCalledWith(30);
    expect(lignes()).toBe(2);
  });

  it('retrouve l’onglet et l’état portés par l’adresse', () => {
    ouvrir({ onglet: 'decisions', etat: 'LEVEE' });

    expect(service.lister).toHaveBeenCalledWith('LEVEE', 0, 20);
    expect(trouver('compteDecisions')?.textContent).toContain('1 à 20 sur 41');
  });

  it('ne propose pas d’ouvrir une fiche que le compte ne peut pas consulter', () => {
    droits = [Action.AYANT_DROIT_CONSULTER];
    ouvrir();

    const liens = Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('td a')).map(a => a.getAttribute('href'));
    expect(liens).toEqual(['/ayant-droit/9/view']);
  });

  it('annonce le chargement', () => {
    service.aVenir.mockReturnValueOnce(NEVER);
    ouvrir();
    expect(trouver('aucuneFinDroitAVenir')?.textContent).toContain('Chargement');
  });
});
