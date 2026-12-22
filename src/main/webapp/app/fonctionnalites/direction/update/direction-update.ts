import { HttpResponse } from '@angular/common/http';
import { Component, ElementRef, OnInit, inject, signal } from '@angular/core';
import { ReactiveFormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';

import { FontAwesomeModule } from '@fortawesome/angular-fontawesome';
import { Observable, finalize, map } from 'rxjs';

import { IRegion } from 'app/fonctionnalites/region/region.model';
import { RegionService } from 'app/fonctionnalites/region/service/region.service';
import { AccountService } from 'app/core/auth';
import { AlertError } from 'app/shared/alert';
import { ConfirmService } from 'app/shared/confirm';
import { focaliserPremierChampEnErreur } from 'app/shared/formulaire/champ-en-erreur';
import { Authority } from 'app/shared/jhipster/constants';
import { TranslateDirective } from 'app/shared/language';
import { IDirection } from '../direction.model';
import { DirectionService } from '../service/direction.service';

import { DirectionFormGroup, DirectionFormService } from './direction-form.service';

@Component({
  selector: 'jhi-direction-update',
  templateUrl: './direction-update.html',
  imports: [TranslateDirective, FontAwesomeModule, AlertError, ReactiveFormsModule],
})
export class DirectionUpdate implements OnInit {
  readonly isSaving = signal(false);

  /** Vrai dès qu'un enregistrement a été tenté sur un formulaire incomplet. */
  readonly saisieIncomplete = signal(false);

  direction: IDirection | null = null;

  regionsSharedCollection = signal<IRegion[]>([]);

  protected directionService = inject(DirectionService);
  protected directionFormService = inject(DirectionFormService);
  protected regionService = inject(RegionService);
  protected accountService = inject(AccountService);
  protected activatedRoute = inject(ActivatedRoute);
  protected readonly confirmService = inject(ConfirmService);
  protected readonly elementRef = inject<ElementRef<HTMLElement>>(ElementRef);

  // eslint-disable-next-line @typescript-eslint/member-ordering
  editForm: DirectionFormGroup = this.directionFormService.createDirectionFormGroup();

  compareRegion = (o1: IRegion | null, o2: IRegion | null): boolean => this.regionService.compareRegion(o1, o2);

  ngOnInit(): void {
    this.activatedRoute.data.subscribe(({ direction }) => {
      this.direction = direction;
      if (direction) {
        this.updateForm(direction);
      }

      this.loadRelationshipsOptions();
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
    const direction = this.directionFormService.getDirection(this.editForm);
    this.confirmService
      .confirmerEnregistrement(direction.id === null, direction.id === null ? 'une direction' : 'cette direction')
      .subscribe(() => {
        this.isSaving.set(true);
        if (direction.id === null) {
          this.subscribeToSaveResponse(this.directionService.create(direction));
        } else {
          this.subscribeToSaveResponse(this.directionService.update(direction));
        }
      });
  }

  protected subscribeToSaveResponse(result: Observable<IDirection | null>): void {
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

  protected updateForm(direction: IDirection): void {
    this.direction = direction;
    this.directionFormService.resetForm(this.editForm, direction);

    this.regionsSharedCollection.update(regions => this.regionService.addRegionToCollectionIfMissing<IRegion>(regions, direction.region));
  }

  protected loadRelationshipsOptions(): void {
    this.regionService
      .query({ size: 100, sort: ['nom,asc'] })
      .pipe(map((res: HttpResponse<IRegion[]>) => res.body ?? []))
      .pipe(map((regions: IRegion[]) => this.regionService.addRegionToCollectionIfMissing<IRegion>(regions, this.direction?.region)))
      .subscribe((regions: IRegion[]) => {
        if (this.accountService.hasAnyAuthority(Authority.ADMIN)) {
          this.regionsSharedCollection.set(regions);
          return;
        }
        // Un compte régional ne tient que les directions de sa région : elle est proposée d'office, et seule.
        const sienne = regions.filter(region => region.id === this.accountService.account()?.region?.id);
        this.regionsSharedCollection.set(sienne);
        if (!this.direction && sienne.length) {
          this.editForm.controls.region.setValue(sienne[0]);
        }
      });
  }
}
