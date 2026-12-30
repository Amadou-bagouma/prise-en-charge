import { HttpResponse } from '@angular/common/http';
import { Component, ElementRef, OnInit, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';

import { FontAwesomeModule } from '@fortawesome/angular-fontawesome';
import { Observable, catchError, distinctUntilChanged, finalize, map, of, switchMap } from 'rxjs';

import { IDemandePriseEnCharge } from 'app/fonctionnalites/demande-prise-en-charge/demande-prise-en-charge.model';
import { DemandePriseEnChargeService } from 'app/fonctionnalites/demande-prise-en-charge/service/demande-prise-en-charge.service';
import { AlertError } from 'app/shared/alert';
import { ConfirmService } from 'app/shared/confirm';
import { ChampDateHeure } from 'app/shared/formulaire/champ-date-heure';
import { focaliserPremierChampEnErreur } from 'app/shared/formulaire/champ-en-erreur';
import { TranslateDirective } from 'app/shared/language';
import { FichierLu, RefusFichier, TYPES_ACCEPTES, lireFichier, refusDuFichier, tailleLisible } from '../fichier-piece';
import { IPieceJustificative, NewPieceJustificative, pieceModifiable } from '../piece-justificative.model';
import { PieceJustificativeService } from '../service/piece-justificative.service';

import { PieceJustificativeFormGroup, PieceJustificativeFormService } from './piece-justificative-form.service';

/** Une grande page demandée d'emblée, les dossiers les plus récents d'abord : celle par défaut du serveur en cacherait. */
const OPTIONS_PAR_LISTE = 500;

@Component({
  selector: 'jhi-piece-justificative-update',
  templateUrl: './piece-justificative-update.html',
  imports: [TranslateDirective, FontAwesomeModule, AlertError, ReactiveFormsModule, ChampDateHeure],
})
export class PieceJustificativeUpdate implements OnInit {
  readonly isSaving = signal(false);

  /** Vrai dès qu'un enregistrement a été tenté sur un formulaire incomplet. */
  readonly saisieIncomplete = signal(false);

  /** Le dossier n'est plus en saisie : arrivé ici par une adresse directe, on ne peut que revenir. */
  readonly verrouillee = signal(false);

  pieceJustificative: IPieceJustificative | null = null;

  demandePriseEnChargesSharedCollection = signal<IDemandePriseEnCharge[]>([]);

  /** Le fichier choisi, encodé pour le transport. Vide en modification tant qu'on ne le remplace pas. */
  readonly fichier = signal<FichierLu | null>(null);
  readonly refus = signal<RefusFichier | null>(null);
  readonly lectureEnCours = signal(false);
  /** Une nouvelle pièce sans document n'apprend rien à qui instruit ; une ancienne garde le sien. */
  readonly fichierObligatoire = signal(true);
  readonly fichierInvalide = computed(() => !!this.refus() || (this.fichierObligatoire() && !this.fichier()));

  /** Catégories exigées par les soins du dossier : le serveur refuse une pièce qui n'en porte aucune. */
  readonly naturesRequises = signal<string[]>([]);

  readonly accept = TYPES_ACCEPTES.join(',');
  readonly tailleLisible = tailleLisible;

  protected pieceJustificativeService = inject(PieceJustificativeService);
  protected pieceJustificativeFormService = inject(PieceJustificativeFormService);
  protected demandePriseEnChargeService = inject(DemandePriseEnChargeService);
  protected activatedRoute = inject(ActivatedRoute);
  protected readonly confirmService = inject(ConfirmService);
  protected readonly elementRef = inject<ElementRef<HTMLElement>>(ElementRef);

  // eslint-disable-next-line @typescript-eslint/member-ordering
  editForm: PieceJustificativeFormGroup = this.pieceJustificativeFormService.createPieceJustificativeFormGroup();

  /** Numéro de la dernière lecture lancée : une lecture plus ancienne qui finit après est ignorée. */
  private derniereLecture = 0;

  constructor() {
    // Le dossier est relu : la liste déroulante ne porte pas les catégories exigées par ses soins.
    this.editForm.controls.demande.valueChanges
      .pipe(
        map(demande => demande?.id),
        distinctUntilChanged(),
        switchMap(id => (id ? this.demandePriseEnChargeService.find(id).pipe(catchError(() => of(null))) : of(null))),
        takeUntilDestroyed(),
      )
      .subscribe(demande => this.definirNaturesRequises(demande));
  }

  compareDemandePriseEnCharge = (o1: IDemandePriseEnCharge | null, o2: IDemandePriseEnCharge | null): boolean =>
    this.demandePriseEnChargeService.compareDemandePriseEnCharge(o1, o2);

  ngOnInit(): void {
    this.activatedRoute.data.subscribe(({ pieceJustificative }) => {
      this.pieceJustificative = pieceJustificative;
      if (pieceJustificative) {
        this.updateForm(pieceJustificative);
      }

      this.loadRelationshipsOptions();
    });
  }

  previousState(): void {
    globalThis.history.back();
  }

  async choisirFichier(event: Event): Promise<void> {
    const choisi = (event.target as HTMLInputElement).files?.[0];
    const lecture = ++this.derniereLecture;
    this.fichier.set(null);
    this.refus.set(choisi ? refusDuFichier(choisi) : null);
    this.lectureEnCours.set(false);
    if (!choisi || this.refus()) {
      return;
    }

    this.lectureEnCours.set(true);
    try {
      const lu = await lireFichier(choisi);
      if (lecture !== this.derniereLecture) {
        return;
      }
      this.fichier.set(lu);
      // Le nom du fichier est proposé comme libellé : le retaper à l'identique n'apprend rien.
      if (!this.editForm.controls.nomFichier.value?.trim()) {
        this.editForm.controls.nomFichier.setValue(lu.nom.replace(/\.[^.]+$/, ''));
      }
    } catch {
      if (lecture === this.derniereLecture) {
        this.refus.set('refusLecture');
      }
    }
    if (lecture === this.derniereLecture) {
      this.lectureEnCours.set(false);
    }
  }

  /** Enregistre, ou montre ce qui manque : un bouton grisé ne dirait pas pourquoi il l'est. */
  enregistrer(): void {
    if (this.lectureEnCours() || this.verrouillee()) {
      return;
    }
    if (this.editForm.invalid || this.fichierInvalide()) {
      this.editForm.markAllAsTouched();
      this.saisieIncomplete.set(true);
      if (this.fichierInvalide()) {
        this.elementRef.nativeElement.querySelector<HTMLElement>('#field_fichier')?.focus();
      } else {
        focaliserPremierChampEnErreur(this.elementRef.nativeElement);
      }
      return;
    }
    this.saisieIncomplete.set(false);
    this.save();
  }

  save(): void {
    const pieceJustificative = this.pieceAEnregistrer();
    this.confirmService
      .confirmerEnregistrement(pieceJustificative.id === null, pieceJustificative.id === null ? 'une pièce justificative' : 'cette pièce')
      .subscribe(() => {
        this.isSaving.set(true);
        if (pieceJustificative.id === null) {
          this.subscribeToSaveResponse(this.pieceJustificativeService.create(pieceJustificative));
        } else {
          this.subscribeToSaveResponse(this.pieceJustificativeService.update(pieceJustificative));
        }
      });
  }

  protected subscribeToSaveResponse(result: Observable<IPieceJustificative | null>): void {
    result.pipe(finalize(() => this.onSaveFinalize())).subscribe({
      next: () => this.onSaveSuccess(),
      error: () => this.onSaveError(),
    });
  }

  protected onSaveSuccess(): void {
    this.previousState();
  }

  protected onSaveError(): void {
    // Api for inheritance.
  }

  protected onSaveFinalize(): void {
    this.isSaving.set(false);
  }

  protected updateForm(pieceJustificative: IPieceJustificative): void {
    this.pieceJustificative = pieceJustificative;
    this.pieceJustificativeFormService.resetForm(this.editForm, pieceJustificative);
    this.fichierObligatoire.set(false);
    // Le serveur refuse de déplacer une pièce d'un dossier à l'autre : l'écran ne le propose pas.
    this.editForm.controls.demande.disable();
    if (!pieceModifiable(pieceJustificative)) {
      this.verrouillee.set(true);
      this.editForm.disable();
    }

    this.demandePriseEnChargesSharedCollection.update(demandePriseEnCharges =>
      this.demandePriseEnChargeService.addDemandePriseEnChargeToCollectionIfMissing<IDemandePriseEnCharge>(
        demandePriseEnCharges,
        pieceJustificative.demande,
      ),
    );
  }

  protected loadRelationshipsOptions(): void {
    this.demandePriseEnChargeService
      .query({ size: OPTIONS_PAR_LISTE, sort: ['id,desc'] })
      .pipe(map((res: HttpResponse<IDemandePriseEnCharge[]>) => res.body ?? []))
      .pipe(
        map((demandePriseEnCharges: IDemandePriseEnCharge[]) =>
          this.demandePriseEnChargeService.addDemandePriseEnChargeToCollectionIfMissing<IDemandePriseEnCharge>(
            demandePriseEnCharges,
            this.pieceJustificative?.demande,
          ),
        ),
      )
      .subscribe((demandePriseEnCharges: IDemandePriseEnCharge[]) => {
        this.demandePriseEnChargesSharedCollection.set(demandePriseEnCharges);
        this.preselectionnerDemande();
      });
  }

  /**
   * La pièce telle qu'elle doit être après l'enregistrement.
   *
   * Le serveur remplace la pièce entière par ce qu'il reçoit : on repart donc de celle qui a été
   * lue, avec son document. N'envoyer que les champs de l'écran effacerait le fichier déposé.
   */
  private pieceAEnregistrer(): IPieceJustificative | NewPieceJustificative {
    const saisie = this.pieceJustificativeFormService.getPieceJustificative(this.editForm);
    const fichier = this.fichier();
    return {
      ...this.pieceJustificative,
      ...saisie,
      ...(fichier && {
        contenu: fichier.contenu,
        contenuContentType: fichier.contenuContentType,
        tailleFichier: fichier.tailleFichier,
      }),
    };
  }

  private definirNaturesRequises(demande: IDemandePriseEnCharge | null): void {
    const natures = (demande?.typeSoins ?? []).flatMap(typeSoin => typeSoin.piecesRequises ?? []);
    this.naturesRequises.set([...new Set(natures.map(nature => nature.trim()).filter(Boolean))]);

    const { naturePiece } = this.editForm.controls;
    if (this.naturesRequises().length > 0) {
      naturePiece.setValidators(Validators.required);
      if (naturePiece.value && !this.naturesRequises().includes(naturePiece.value)) {
        naturePiece.setValue(null);
      }
    } else {
      naturePiece.clearValidators();
      if (!this.pieceJustificative) {
        naturePiece.setValue(null);
      }
    }
    naturePiece.updateValueAndValidity();
  }

  /**
   * Saisie lancée depuis un dossier : la demande est déjà connue, on ne la redemande pas.
   *
   * La demande est relue sur le serveur plutôt que cherchée dans la liste déroulante : celle-ci
   * ne contient que la première page, et le dossier d'où l'on vient peut très bien ne pas y
   * être. Le rattachement reste modifiable, mais n'est posé que sur une création, pour ne
   * jamais réécrire en silence celui d'une pièce existante.
   */
  private preselectionnerDemande(): void {
    const demandeDemandee = this.activatedRoute.snapshot.queryParamMap.get('demande');
    if (this.pieceJustificative?.id || !demandeDemandee) {
      return;
    }
    this.demandePriseEnChargeService.find(Number(demandeDemandee)).subscribe(demande => {
      if (!demande) {
        return;
      }
      this.demandePriseEnChargesSharedCollection.update(demandes =>
        this.demandePriseEnChargeService.addDemandePriseEnChargeToCollectionIfMissing<IDemandePriseEnCharge>(demandes, demande),
      );
      this.editForm.patchValue({ demande });
    });
  }
}
