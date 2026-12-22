import { Component, ElementRef, OnInit, computed, inject, signal } from '@angular/core';
import { ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';

import { FontAwesomeModule } from '@fortawesome/angular-fontawesome';
import { Observable, finalize } from 'rxjs';

import { AccountService } from 'app/core/auth';
import { IRegion } from 'app/fonctionnalites/region/region.model';
import { RegionService } from 'app/fonctionnalites/region/service/region.service';
import { AlertError } from 'app/shared/alert';
import { Authority } from 'app/shared/jhipster/constants';
import { ConfirmService } from 'app/shared/confirm';
import { focaliserPremierChampEnErreur } from 'app/shared/formulaire/champ-en-erreur';
import { TranslateDirective } from 'app/shared/language';
import { IEtablissementSante } from '../etablissement-sante.model';
import { EtablissementSanteService } from '../service/etablissement-sante.service';

import { EtablissementSanteFormGroup, EtablissementSanteFormService } from './etablissement-sante-form.service';

@Component({
  selector: 'jhi-etablissement-sante-update',
  templateUrl: './etablissement-sante-update.html',
  imports: [TranslateDirective, FontAwesomeModule, AlertError, ReactiveFormsModule],
})
export class EtablissementSanteUpdate implements OnInit {
  readonly isSaving = signal(false);

  /** Vrai dès qu'un enregistrement a été tenté sur un formulaire incomplet. */
  readonly saisieIncomplete = signal(false);

  etablissementSante: IEtablissementSante | null = null;

  protected etablissementSanteService = inject(EtablissementSanteService);
  protected etablissementSanteFormService = inject(EtablissementSanteFormService);
  protected activatedRoute = inject(ActivatedRoute);
  protected readonly confirmService = inject(ConfirmService);
  protected readonly elementRef = inject<ElementRef<HTMLElement>>(ElementRef);
  protected readonly regionService = inject(RegionService);
  private readonly accountService = inject(AccountService);

  /**
   * L'administration choisit la région de l'établissement. Tout autre compte ne gère que ceux de
   * sa région : le serveur la pose d'office, l'écran se contente de la nommer.
   */
  readonly estAdministrateur = computed(() => this.accountService.hasAnyAuthority(Authority.ADMIN));
  readonly regionDuCompte = computed(() => this.accountService.account()?.region?.nom ?? null);
  readonly regions = signal<IRegion[]>([]);

  compareRegion = (o1: IRegion | null, o2: IRegion | null): boolean => this.regionService.compareRegion(o1, o2);

  // eslint-disable-next-line @typescript-eslint/member-ordering
  editForm: EtablissementSanteFormGroup = this.etablissementSanteFormService.createEtablissementSanteFormGroup();

  ngOnInit(): void {
    this.activatedRoute.data.subscribe(({ etablissementSante }) => {
      this.etablissementSante = etablissementSante;
      if (etablissementSante) {
        this.updateForm(etablissementSante);
      }
      if (this.estAdministrateur()) {
        // Sans région, l'établissement ne serait visible de personne d'autre que l'administration.
        this.editForm.controls.region.addValidators(Validators.required);
        this.editForm.controls.region.updateValueAndValidity();
        this.chargerRegions();
      }
    });
  }

  previousState(): void {
    globalThis.history.back();
  }

  /** Enregistre, ou montre ce qui manque : un bouton grisé ne dirait pas pourquoi il l'est. */
  enregistrer(): void {
    if (this.editForm.invalid) {
      this.editForm.markAllAsTouched();
      this.saisieIncomplete.set(true);
      focaliserPremierChampEnErreur(this.elementRef.nativeElement);
      return;
    }
    this.saisieIncomplete.set(false);
    this.save();
  }

  save(): void {
    const etablissementSante = this.etablissementSanteFormService.getEtablissementSante(this.editForm);
    this.confirmService
      .confirmerEnregistrement(
        etablissementSante.id === null,
        etablissementSante.id === null ? 'un établissement de santé' : 'cet établissement',
      )
      .subscribe(() => {
        this.isSaving.set(true);
        if (etablissementSante.id === null) {
          this.subscribeToSaveResponse(this.etablissementSanteService.create(etablissementSante));
        } else {
          this.subscribeToSaveResponse(this.etablissementSanteService.update(etablissementSante));
        }
      });
  }

  protected subscribeToSaveResponse(result: Observable<IEtablissementSante | null>): void {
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

  private chargerRegions(): void {
    this.regionService.query({ size: 100, sort: ['nom,asc'] }).subscribe(res => {
      this.regions.set(this.regionService.addRegionToCollectionIfMissing<IRegion>(res.body ?? [], this.etablissementSante?.region));
    });
  }

  protected updateForm(etablissementSante: IEtablissementSante): void {
    this.etablissementSante = etablissementSante;
    this.etablissementSanteFormService.resetForm(this.editForm, etablissementSante);
  }
}
