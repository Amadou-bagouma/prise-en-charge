import { beforeEach, describe, expect, it, vi } from 'vitest';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { Type } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { FaIconLibrary } from '@fortawesome/angular-fontawesome';
import { fas } from '@fortawesome/free-solid-svg-icons';
import { provideTranslateService } from '@ngx-translate/core';
import { of } from 'rxjs';

import { Account, AccountService } from 'app/core/auth';
import { AgentDetail } from 'app/fonctionnalites/agent/detail/agent-detail';
import { BoiteReception } from 'app/fonctionnalites/boite-reception/list/boite-reception';
import { DemandePriseEnChargeDetail } from 'app/fonctionnalites/demande-prise-en-charge/detail/demande-prise-en-charge-detail';
import { IDemandePriseEnCharge } from 'app/fonctionnalites/demande-prise-en-charge/demande-prise-en-charge.model';
import { EspaceAgent } from 'app/fonctionnalites/espace-agent/espace-agent';
import { Notification } from 'app/fonctionnalites/notification/list/notification';
import { Parametre } from 'app/fonctionnalites/parametre/parametre';
import { IParametre } from 'app/fonctionnalites/parametre/parametre.model';
import { ParametreService } from 'app/fonctionnalites/parametre/service/parametre.service';
import { peutOuvrir } from './ecrans';

/** Un bouton dont le geste serait refusé par le serveur ne s'affiche pas. */
describe('Boutons selon les droits du compte', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideTranslateService(), provideHttpClientTesting(), provideRouter([])],
    });
    TestBed.inject(FaIconLibrary).addIconPacks(fas);
  });

  const connecter = (...authorities: string[]): void =>
    TestBed.inject(AccountService).authenticate({ login: 'moi', authorities, activated: true, agent: { id: 1 } } as unknown as Account);

  const present = (fixture: ComponentFixture<unknown>, dataCy: string): boolean =>
    !!(fixture.nativeElement as HTMLElement).querySelector(`[data-cy="${dataCy}"]`);

  const afficher = <T>(composant: Type<T>, preparer: (comp: T) => void = () => undefined): ComponentFixture<T> => {
    const fixture = TestBed.createComponent(composant);
    fixture.detectChanges();
    preparer(fixture.componentInstance);
    fixture.detectChanges();
    return fixture;
  };

  const avis = (comp: Notification): void => {
    comp.notifications.set([{ id: 1, lu: false, titre: 'Avis' }]);
  };

  it.each([
    { droits: ['ROLE_NOTIFICATION_CONSULTER'], lire: false, supprimer: false },
    { droits: ['ROLE_NOTIFICATION_CONSULTER', 'ROLE_NOTIFICATION_MARQUER_LUE'], lire: true, supprimer: false },
    { droits: ['ROLE_ADMIN'], lire: true, supprimer: true },
  ])('avis avec $droits', ({ droits, lire, supprimer }) => {
    connecter(...droits);
    const fixture = afficher(Notification, avis);
    expect(present(fixture, 'marquerToutLu')).toBe(lire);
    expect(present(fixture, 'marquerLue')).toBe(lire);
    expect(present(fixture, 'entityDeleteButton')).toBe(supprimer);
  });

  it.each([
    { droits: ['ROLE_BOITE_CONSULTER'], visible: false },
    { droits: ['ROLE_BOITE_CONSULTER', 'ROLE_TACHE_PRENDRE_EN_CHARGE'], visible: true },
  ])('prendre une tâche en charge avec $droits', ({ droits, visible }) => {
    connecter(...droits);
    const fixture = afficher(BoiteReception, comp => {
      comp.isLoading.set(false);
      comp.premierChargement.set(false);
      comp.taches.set([{ id: 1, lu: false }]);
    });
    expect(present(fixture, 'prendre')).toBe(visible);
    expect(present(fixture, 'marquerLue')).toBe(false);
  });

  it.each([
    { droits: ['ROLE_ESPACE_AGENT'], visible: false },
    { droits: ['ROLE_ESPACE_AGENT', 'ROLE_DEMANDE_CREER'], visible: true },
  ])('ouvrir une demande depuis son espace avec $droits', ({ droits, visible }) => {
    connecter(...droits);
    expect(present(afficher(EspaceAgent), 'ouvrirDemande')).toBe(visible);
  });

  it.each([
    { droits: ['ROLE_REFERENTIEL_CONSULTER'], modifiable: false },
    { droits: ['ROLE_REFERENTIEL_CONSULTER', 'ROLE_REFERENTIEL_MODIFIER'], modifiable: true },
  ])('paramètres avec $droits', async ({ droits, modifiable }) => {
    connecter(...droits);
    vi.spyOn(TestBed.inject(ParametreService), 'query').mockReturnValue(
      of([
        { id: 1, code: 'AGE', libelle: 'Âge', type: 'ENTIER', valeur: '60' },
        { id: 2, code: 'SIGNATURE', libelle: 'Signature', type: 'IMAGE' },
      ] as unknown as IParametre[]),
    );
    const fixture = afficher(Parametre);
    await fixture.whenStable();
    fixture.detectChanges();
    expect(present(fixture, 'enregistrer-AGE')).toBe(modifiable);
    expect(present(fixture, 'image-SIGNATURE')).toBe(modifiable);
    expect((fixture.nativeElement as HTMLElement).querySelector<HTMLInputElement>('[data-cy="valeur-AGE"]')?.disabled).toBe(!modifiable);
  });

  it.each([
    { droits: ['ROLE_AYANT_DROIT_CONSULTER'], supprimable: false },
    { droits: ['ROLE_AYANT_DROIT_SUPPRIMER'], supprimable: true },
  ])('supprimer un ayant droit en saisie avec $droits', ({ droits, supprimable }) => {
    connecter(...droits);
    const comp = TestBed.createComponent(AgentDetail).componentInstance;
    expect(comp.estSupprimable({ id: 1, statutValidation: 'EN_SAISIE' })).toBe(supprimable);
  });

  it.each([
    { auteur: 'moi', visible: false },
    { auteur: 'autre', visible: true },
  ])('viser un dossier saisi par $auteur', ({ auteur, visible }) => {
    connecter('ROLE_VALIDATEUR_DRH');
    const comp = TestBed.createComponent(DemandePriseEnChargeDetail).componentInstance;
    comp.current.set({
      id: 1,
      statut: 'EN_ATTENTE_VALIDATION_DRH',
      gestionnaireCreateur: { id: 1, login: auteur },
    } as unknown as IDemandePriseEnCharge);
    expect(comp.canValiderOuRejeter()).toBe(visible);
  });

  it.each([
    { droits: ['ROLE_DEMANDE_SUPPRIMER'], auteur: 'moi', visible: true },
    { droits: ['ROLE_DEMANDE_SUPPRIMER'], auteur: 'autre', visible: false },
    { droits: ['ROLE_DEMANDE_MODIFIER'], auteur: 'moi', visible: false },
    { droits: ['ROLE_ADMIN'], auteur: 'autre', visible: true },
  ])('supprimer un brouillon de $auteur avec $droits', ({ droits, auteur, visible }) => {
    connecter(...droits);
    const comp = TestBed.createComponent(DemandePriseEnChargeDetail).componentInstance;
    comp.current.set({ id: 1, statut: 'EN_SAISIE', gestionnaireCreateur: { id: 1, login: auteur } } as unknown as IDemandePriseEnCharge);
    expect(comp.canSupprimer()).toBe(visible);
  });

  it.each([
    { droits: ['ROLE_AGENT_CONSULTER', 'ROLE_CARTE_CONSULTER'], lien: ['/agent', 1, 'view'], ouvert: true },
    // Le gestionnaire lit les agents pour choisir l'assuré d'une demande : le module lui reste fermé.
    { droits: ['ROLE_AGENT_CONSULTER', 'ROLE_DEMANDE_CREER'], lien: ['/agent', 1, 'view'], ouvert: false },
    { droits: ['ROLE_CARTE_VALIDER_DRH_1'], lien: ['/carte-beneficiaire', 1, 'view'], ouvert: true },
    { droits: ['ROLE_CARTE_CONSULTER'], lien: ['/carte-beneficiaire', 1, 'print'], ouvert: false },
    { droits: ['ROLE_REFERENTIEL_CONSULTER', 'ROLE_ETABLISSEMENT_CREER'], lien: ['/etablissement-sante', 1, 'view'], ouvert: true },
    { droits: ['ROLE_REFERENTIEL_CONSULTER'], lien: ['/direction', 1, 'view'], ouvert: false },
    { droits: ['ROLE_PROFIL_CONSULTER'], lien: ['/profil', 1, 'view'], ouvert: false },
  ])('le lien $lien avec $droits', ({ droits, lien, ouvert }) => {
    connecter(...droits);
    expect(peutOuvrir(TestBed.inject(AccountService), lien)).toBe(ouvert);
  });
});
