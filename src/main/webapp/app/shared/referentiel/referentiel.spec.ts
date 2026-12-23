import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { FaIconLibrary } from '@fortawesome/angular-fontawesome';
import { provideTranslateService } from '@ngx-translate/core';

import { fontAwesomeIcons } from 'app/config/font-awesome-icons';
import { Account, AccountService } from 'app/core/auth';

import { ElementsRattaches } from './elements-rattaches';
import { RattachementsService } from './rattachements';
import { SuppressionReferentiel } from './suppression-referentiel';

describe('Éléments rattachés au référentiel', () => {
  let http: HttpTestingController;
  const connecter = (compte: Partial<Account>): void => TestBed.inject(AccountService).authenticate({ login: 'awa', ...compte } as Account);
  const texte = (fixture: ComponentFixture<unknown>): string => (fixture.nativeElement as HTMLElement).textContent.replace(/\s+/g, ' ');

  beforeEach(() => {
    vi.useRealTimers();
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideTranslateService(), provideHttpClient(), provideHttpClientTesting()],
    });
    TestBed.inject(FaIconLibrary).addIcons(...fontAwesomeIcons);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  const natures = (id: number, regionId = id): string[] =>
    TestBed.inject(RattachementsService)
      .liens('region', id, regionId)
      .map(lien => lien.pluriel);

  it('compte tout pour l’administration', () => {
    connecter({ authorities: ['ROLE_ADMIN'] });

    expect(natures(2)).toEqual(['directions', 'établissements de santé', 'agents']);
  });

  it('n’annonce pas à un compte régional les chiffres de sa région pour ceux d’une autre', () => {
    connecter({ authorities: ['ROLE_REFERENTIEL_CONSULTER', 'ROLE_AGENT_CONSULTER'], region: { id: 1 } } as Partial<Account>);

    expect(natures(1)).toEqual(['directions', 'établissements de santé', 'agents']);
    expect(natures(2)).toEqual(['directions']);
    expect(TestBed.inject(RattachementsService).liens('gestion', 3)[0].pluriel).toBe('agents de votre région');
  });

  it('ne compte pas les agents sans le droit de les consulter', () => {
    connecter({ authorities: ['ROLE_REFERENTIEL_CONSULTER'] });

    expect(TestBed.inject(RattachementsService).liens('fonction', 3)).toEqual([]);
  });

  it('mène à la liste déjà filtrée', async () => {
    connecter({ authorities: ['ROLE_ADMIN'] });
    const fixture = TestBed.createComponent(ElementsRattaches);
    fixture.componentRef.setInput('nature', 'fonction');
    fixture.componentRef.setInput('id', 7);
    fixture.detectChanges();
    http.expectOne(requete => requete.url.endsWith('api/agents/count') && requete.params.get('fonctionId.equals') === '7').flush(12);
    await fixture.whenStable();
    fixture.detectChanges();

    expect(texte(fixture)).toContain('12 agents');
    const lien = (fixture.nativeElement as HTMLElement).querySelector('a')!;
    expect(decodeURIComponent(lien.getAttribute('href')!)).toBe('/agent?filter[fonctionId.equals]=7');
  });

  const fenetre = async (nombre: number | null): Promise<ComponentFixture<SuppressionReferentiel>> => {
    connecter({ authorities: ['ROLE_ADMIN'] });
    const fixture = TestBed.createComponent(SuppressionReferentiel);
    for (const [cle, valeur] of Object.entries({ quoi: 'la gestion', nom: 'Gestion technique', id: 4, nature: 'gestion' })) {
      fixture.componentRef.setInput(cle, valeur);
    }
    fixture.detectChanges();
    const requete = http.expectOne(appel => appel.url.endsWith('api/agents/count'));
    if (nombre === null) {
      requete.flush(null, { status: 500, statusText: 'Erreur' });
    } else {
      requete.flush(nombre);
    }
    await fixture.whenStable();
    fixture.detectChanges();
    return fixture;
  };
  const bouton = (fixture: ComponentFixture<unknown>): Element | null =>
    (fixture.nativeElement as HTMLElement).querySelector('[data-cy="entityConfirmDeleteButton"]');

  it('refuse d’avance de supprimer ce qui sert encore', async () => {
    const fixture = await fenetre(3);

    expect(texte(fixture)).toContain('3 agents');
    expect(bouton(fixture)).toBeNull();
  });

  it('nomme ce qui va disparaître, et laisse le serveur juger quand le compte est inconnu', async () => {
    for (const nombre of [0, null]) {
      const fixture = await fenetre(nombre);

      expect(texte(fixture)).toContain('« Gestion technique »');
      expect(bouton(fixture)).not.toBeNull();
      fixture.destroy();
    }
  });
});
