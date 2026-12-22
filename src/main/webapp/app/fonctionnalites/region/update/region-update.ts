import { Component, ElementRef, OnInit, inject, signal } from '@angular/core';
import { ReactiveFormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';

import { FontAwesomeModule } from '@fortawesome/angular-fontawesome';
import { Observable, finalize } from 'rxjs';

import { AlertError } from 'app/shared/alert';
import { ConfirmService } from 'app/shared/confirm';
import { focaliserPremierChampEnErreur } from 'app/shared/formulaire/champ-en-erreur';
import { TranslateDirective } from 'app/shared/language';
import { IRegion } from '../region.model';
import { RegionService } from '../service/region.service';

import { RegionFormGroup, RegionFormService } from './region-form.service';

@Component({
  selector: 'jhi-region-update',
  templateUrl: './region-update.html',
  imports: [TranslateDirective, FontAwesomeModule, AlertError, ReactiveFormsModule],
})
export class RegionUpdate implements OnInit {
  readonly isSaving = signal(false);

  /** Vrai dès qu'un enregistrement a été tenté sur un formulaire incomplet. */
  readonly saisieIncomplete = signal(false);

  region: IRegion | null = null;

  protected regionService = inject(RegionService);
  protected regionFormService = inject(RegionFormService);
  protected activatedRoute = inject(ActivatedRoute);
  protected readonly confirmService = inject(ConfirmService);
  protected readonly elementRef = inject<ElementRef<HTMLElement>>(ElementRef);

  // eslint-disable-next-line @typescript-eslint/member-ordering
  editForm: RegionFormGroup = this.regionFormService.createRegionFormGroup();

  ngOnInit(): void {
    this.activatedRoute.data.subscribe(({ region }) => {
      this.region = region;
      if (region) {
        this.updateForm(region);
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
    const region = this.regionFormService.getRegion(this.editForm);
    this.confirmService.confirmerEnregistrement(region.id === null, region.id === null ? 'une région' : 'cette région').subscribe(() => {
      this.isSaving.set(true);
      if (region.id === null) {
        this.subscribeToSaveResponse(this.regionService.create(region));
      } else {
        this.subscribeToSaveResponse(this.regionService.update(region));
      }
    });
  }

  protected subscribeToSaveResponse(result: Observable<IRegion | null>): void {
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

  protected updateForm(region: IRegion): void {
    this.region = region;
    this.regionFormService.resetForm(this.editForm, region);
  }
}
