import { beforeEach, describe, expect, it, vi } from 'vitest';
import { HttpResponse } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap } from '@angular/router';

import { FaIconLibrary } from '@fortawesome/angular-fontawesome';
import { provideTranslateService } from '@ngx-translate/core';
import dayjs from 'dayjs/esm';
import { Subject, from, of } from 'rxjs';

import { IDemandePriseEnCharge } from 'app/fonctionnalites/demande-prise-en-charge/demande-prise-en-charge.model';
import { DemandePriseEnChargeService } from 'app/fonctionnalites/demande-prise-en-charge/service/demande-prise-en-charge.service';
import { fontAwesomeIcons } from 'app/config/font-awesome-icons';
import { ConfirmService } from 'app/shared/confirm';

import { IPieceJustificative } from '../piece-justificative.model';
import { PieceJustificativeService } from '../service/piece-justificative.service';

import { PieceJustificativeFormService } from './piece-justificative-form.service';
import { PieceJustificativeUpdate } from './piece-justificative-update';

const evenement = (fichier: File): Event => ({ target: { files: [fichier] } }) as unknown as Event;

describe('PieceJustificative Management Update Component', () => {
  let comp: PieceJustificativeUpdate;
  let fixture: ComponentFixture<PieceJustificativeUpdate>;
  let activatedRoute: ActivatedRoute;
  let pieceJustificativeFormService: PieceJustificativeFormService;
  let pieceJustificativeService: PieceJustificativeService;
  let demandePriseEnChargeService: DemandePriseEnChargeService;

  beforeEach(() => {
    // D'autres specs laissent une horloge simulée : la lecture d'un fichier n'y finirait jamais.
    vi.useRealTimers();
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
            snapshot: { queryParamMap: convertToParamMap({}) },
          },
        },
      ],
    });

    fixture = TestBed.createComponent(PieceJustificativeUpdate);
    activatedRoute = TestBed.inject(ActivatedRoute);
    pieceJustificativeFormService = TestBed.inject(PieceJustificativeFormService);
    pieceJustificativeService = TestBed.inject(PieceJustificativeService);
    demandePriseEnChargeService = TestBed.inject(DemandePriseEnChargeService);

    comp = fixture.componentInstance;
  });

  describe('ngOnInit', () => {
    it('should call DemandePriseEnCharge query and add missing value', () => {
      const pieceJustificative: IPieceJustificative = { id: 20717 };
      const demande: IDemandePriseEnCharge = { id: 17525 };
      pieceJustificative.demande = demande;

      const demandePriseEnChargeCollection: IDemandePriseEnCharge[] = [{ id: 17525 }];
      vi.spyOn(demandePriseEnChargeService, 'query').mockReturnValue(of(new HttpResponse({ body: demandePriseEnChargeCollection })));
      const additionalDemandePriseEnCharges = [demande];
      const expectedCollection: IDemandePriseEnCharge[] = [...additionalDemandePriseEnCharges, ...demandePriseEnChargeCollection];
      vi.spyOn(demandePriseEnChargeService, 'addDemandePriseEnChargeToCollectionIfMissing').mockReturnValue(expectedCollection);

      activatedRoute.data = of({ pieceJustificative });
      comp.ngOnInit();

      expect(demandePriseEnChargeService.query).toHaveBeenCalled();
      expect(demandePriseEnChargeService.addDemandePriseEnChargeToCollectionIfMissing).toHaveBeenCalledWith(
        demandePriseEnChargeCollection,
        ...additionalDemandePriseEnCharges.map(i => expect.objectContaining(i) as typeof i),
      );
      expect(comp.demandePriseEnChargesSharedCollection()).toEqual(expectedCollection);
    });

    it('should update editForm', () => {
      const pieceJustificative: IPieceJustificative = { id: 20717 };
      const demande: IDemandePriseEnCharge = { id: 17525 };
      pieceJustificative.demande = demande;

      activatedRoute.data = of({ pieceJustificative });
      comp.ngOnInit();

      expect(comp.demandePriseEnChargesSharedCollection()).toContainEqual(demande);
      expect(comp.pieceJustificative).toEqual(pieceJustificative);
    });
  });

  describe('save', () => {
    it('should call update service on save for existing entity', () => {
      // GIVEN
      const saveSubject = new Subject<IPieceJustificative>();
      const pieceJustificative = { id: 17302 };
      vi.spyOn(pieceJustificativeFormService, 'getPieceJustificative').mockReturnValue(pieceJustificative);
      vi.spyOn(pieceJustificativeService, 'update').mockReturnValue(saveSubject);
      vi.spyOn(comp, 'previousState');
      activatedRoute.data = of({ pieceJustificative });
      comp.ngOnInit();

      // WHEN
      comp.save();
      expect(comp.isSaving()).toEqual(true);
      saveSubject.next(pieceJustificative);
      saveSubject.complete();

      // THEN
      expect(pieceJustificativeFormService.getPieceJustificative).toHaveBeenCalled();
      expect(comp.previousState).toHaveBeenCalled();
      expect(pieceJustificativeService.update).toHaveBeenCalledWith(expect.objectContaining(pieceJustificative));
      expect(comp.isSaving()).toEqual(false);
    });

    it('should call create service on save for new entity', () => {
      // GIVEN
      const saveSubject = new Subject<IPieceJustificative>();
      const pieceJustificative = { id: 17302 };
      vi.spyOn(pieceJustificativeFormService, 'getPieceJustificative').mockReturnValue({ id: null });
      vi.spyOn(pieceJustificativeService, 'create').mockReturnValue(saveSubject);
      vi.spyOn(comp, 'previousState');
      activatedRoute.data = of({ pieceJustificative: null });
      comp.ngOnInit();

      // WHEN
      comp.save();
      expect(comp.isSaving()).toEqual(true);
      saveSubject.next(pieceJustificative);
      saveSubject.complete();

      // THEN
      expect(pieceJustificativeFormService.getPieceJustificative).toHaveBeenCalled();
      expect(pieceJustificativeService.create).toHaveBeenCalled();
      expect(comp.isSaving()).toEqual(false);
      expect(comp.previousState).toHaveBeenCalled();
    });

    it('should set isSaving to false on error', () => {
      // GIVEN
      const saveSubject = new Subject<IPieceJustificative>();
      const pieceJustificative = { id: 17302 };
      vi.spyOn(pieceJustificativeService, 'update').mockReturnValue(saveSubject);
      vi.spyOn(comp, 'previousState');
      activatedRoute.data = of({ pieceJustificative });
      comp.ngOnInit();

      // WHEN
      comp.save();
      expect(comp.isSaving()).toEqual(true);
      saveSubject.error('This is an error!');

      // THEN
      expect(pieceJustificativeService.update).toHaveBeenCalled();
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
  });

  describe('enregistrer', () => {
    beforeEach(() => {
      TestBed.inject(FaIconLibrary).addIcons(...fontAwesomeIcons);
      vi.spyOn(pieceJustificativeService, 'create').mockReturnValue(new Subject<IPieceJustificative>());
      activatedRoute.data = of({ pieceJustificative: null });
      fixture.detectChanges();
    });

    it('révèle les erreurs sans rien envoyer quand la saisie est incomplète', () => {
      comp.enregistrer();
      fixture.detectChanges();

      const page = fixture.nativeElement as HTMLElement;
      expect(pieceJustificativeService.create).not.toHaveBeenCalled();
      expect(page.querySelector('[data-cy="saisieIncomplete"]')).not.toBeNull();
      for (const champ of ['fichier', 'nomFichier', 'demande']) {
        expect(page.querySelector(`#erreur_${champ}`)).not.toBeNull();
        expect(page.querySelector(`#field_${champ}`)?.getAttribute('aria-describedby')).toContain(`erreur_${champ}`);
      }
    });

    it('envoie le contenu du fichier choisi, et propose son nom', async () => {
      await comp.choisirFichier(evenement(new File(['abc'], 'ordonnance.pdf', { type: 'application/pdf' })));
      comp.editForm.patchValue({ demande: { id: 9 } });

      comp.enregistrer();

      expect(pieceJustificativeService.create).toHaveBeenCalledWith(
        expect.objectContaining({
          nomFichier: 'ordonnance',
          contenu: btoa('abc'),
          contenuContentType: 'application/pdf',
          tailleFichier: 3,
        }),
      );
    });

    it("refuse un format que le serveur n'accepte pas", async () => {
      await comp.choisirFichier(evenement(new File(['abc'], 'note.txt', { type: 'text/plain' })));
      comp.editForm.patchValue({ nomFichier: 'note', demande: { id: 9 } });

      comp.enregistrer();

      expect(comp.refus()).toBe('refusType');
      expect(pieceJustificativeService.create).not.toHaveBeenCalled();
    });

    it('exige une catégorie quand les soins du dossier en demandent une', async () => {
      vi.spyOn(demandePriseEnChargeService, 'find').mockReturnValue(of({ id: 9, typeSoins: [{ id: 1, piecesRequises: ['Ordonnance'] }] }));
      await comp.choisirFichier(evenement(new File(['abc'], 'ordonnance.pdf', { type: 'application/pdf' })));
      comp.editForm.patchValue({ demande: { id: 9 } });

      comp.enregistrer();
      expect(pieceJustificativeService.create).not.toHaveBeenCalled();

      comp.editForm.patchValue({ naturePiece: 'Ordonnance' });
      comp.enregistrer();
      expect(pieceJustificativeService.create).toHaveBeenCalledWith(expect.objectContaining({ naturePiece: 'Ordonnance' }));
    });
  });

  describe('modification', () => {
    const existante: IPieceJustificative = {
      id: 5,
      nomFichier: 'ancien nom',
      cheminFichier: 'A-12',
      naturePiece: 'Ordonnance',
      contenu: 'QUJD',
      contenuContentType: 'application/pdf',
      tailleFichier: 3,
      dateAjout: dayjs(),
      demande: { id: 9, statut: 'EN_SAISIE' },
    };

    beforeEach(() => {
      TestBed.inject(FaIconLibrary).addIcons(...fontAwesomeIcons);
      vi.spyOn(pieceJustificativeService, 'update').mockReturnValue(new Subject<IPieceJustificative>());
      activatedRoute.data = of({ pieceJustificative: existante });
      fixture.detectChanges();
    });

    it.each(['EN_ATTENTE_VALIDATION_INFIRMERIE', 'RETOURNEE', 'NOUVELLE'] as const)('ne modifie rien quand le dossier est %s', statut => {
      activatedRoute.data = of({ pieceJustificative: { id: 5, nomFichier: 'devis', demande: { id: 9, statut } } });
      comp.ngOnInit();
      fixture.detectChanges();
      vi.spyOn(pieceJustificativeService, 'update');

      comp.enregistrer();

      const page = fixture.nativeElement as HTMLElement;
      expect(page.querySelector('[data-cy="pieceVerrouillee"]')).not.toBeNull();
      expect(page.querySelector('[data-cy="entityCreateSaveButton"]')).toBeNull();
      expect(pieceJustificativeService.update).not.toHaveBeenCalled();
    });

    it('conserve le document déposé quand on ne change que le nom', () => {
      comp.editForm.patchValue({ nomFichier: 'nouveau nom' });

      comp.enregistrer();

      const { contenu, contenuContentType, naturePiece, cheminFichier, demande } = existante;
      expect(pieceJustificativeService.update).toHaveBeenCalledWith(
        expect.objectContaining({ id: 5, nomFichier: 'nouveau nom', contenu, contenuContentType, naturePiece, cheminFichier, demande }),
      );
    });

    it('remplace le document quand un autre fichier est choisi', async () => {
      await comp.choisirFichier(evenement(new File(['xyz'], 'scan.png', { type: 'image/png' })));

      comp.enregistrer();

      expect(pieceJustificativeService.update).toHaveBeenCalledWith(
        expect.objectContaining({ nomFichier: 'ancien nom', contenu: btoa('xyz'), contenuContentType: 'image/png' }),
      );
    });
  });
});
