import { beforeEach, describe, expect, it, vi } from 'vitest';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute } from '@angular/router';

import { FaIconLibrary } from '@fortawesome/angular-fontawesome';
import { provideTranslateService } from '@ngx-translate/core';
import { Subject, of } from 'rxjs';

import { fontAwesomeIcons } from 'app/config/font-awesome-icons';
import { ConfirmService } from 'app/shared/confirm';

import { ProfilService } from '../service/profil.service';
import { IProfil } from '../profil.model';

import { ProfilUpdate } from './profil-update';

describe('Profil Management Update Component', () => {
  let comp: ProfilUpdate;
  let fixture: ComponentFixture<ProfilUpdate>;
  let activatedRoute: ActivatedRoute;
  let profilService: ProfilService;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        { provide: ConfirmService, useValue: { confirmerEnregistrement: () => of(undefined) } },
        provideTranslateService(),
        provideHttpClientTesting(),
        { provide: ActivatedRoute, useValue: {} },
      ],
    });

    fixture = TestBed.createComponent(ProfilUpdate);
    activatedRoute = TestBed.inject(ActivatedRoute);
    profilService = TestBed.inject(ProfilService);
    comp = fixture.componentInstance;
  });

  describe('enregistrer', () => {
    beforeEach(() => {
      TestBed.inject(FaIconLibrary).addIcons(...fontAwesomeIcons);
      vi.spyOn(profilService, 'create').mockReturnValue(new Subject<IProfil>());
      activatedRoute.data = of({ profil: null });
      fixture.detectChanges();
    });

    it('révèle les erreurs sans rien envoyer quand la saisie est incomplète', () => {
      comp.enregistrer();
      fixture.detectChanges();

      const page = fixture.nativeElement as HTMLElement;
      expect(profilService.create).not.toHaveBeenCalled();
      expect(page.querySelector('[data-cy="saisieIncomplete"]')).not.toBeNull();
      for (const champ of ['nom']) {
        expect(page.querySelector(`#erreur_${champ}`)).not.toBeNull();
        expect(page.querySelector(`#field_${champ}`)?.getAttribute('aria-describedby')).toContain(`erreur_${champ}`);
      }
    });

    it('enregistre quand les champs obligatoires sont remplis', () => {
      comp.editForm.patchValue({ nom: 'Profil de test', authorities: ['ROLE_TEST'] });

      comp.enregistrer();

      expect(profilService.create).toHaveBeenCalled();
      expect(comp.saisieIncomplete()).toBe(false);
    });
  });
});
