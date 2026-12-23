import { Component, ElementRef, OnInit, inject, signal } from '@angular/core';
import { ReactiveFormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';

import { FontAwesomeModule } from '@fortawesome/angular-fontawesome';
import { Observable, finalize } from 'rxjs';

import { AlertError } from 'app/shared/alert';
import { ConfirmService } from 'app/shared/confirm';
import { focaliserPremierChampEnErreur } from 'app/shared/formulaire/champ-en-erreur';
import { TranslateDirective } from 'app/shared/language';
import { ITypeSoin } from '../type-soin.model';
import { TypeSoinService } from '../service/type-soin.service';

import { TypeSoinFormGroup, TypeSoinFormService } from './type-soin-form.service';

@Component({
  selector: 'jhi-type-soin-update',
  templateUrl: './type-soin-update.html',
  imports: [TranslateDirective, FontAwesomeModule, AlertError, ReactiveFormsModule],
})
export class TypeSoinUpdate implements OnInit {
  readonly isSaving = signal(false);

  /** Vrai dès qu'un enregistrement a été tenté sur un formulaire incomplet. */
  readonly saisieIncomplete = signal(false);

  typeSoin: ITypeSoin | null = null;

  protected typeSoinService = inject(TypeSoinService);
  protected typeSoinFormService = inject(TypeSoinFormService);
  protected activatedRoute = inject(ActivatedRoute);
  protected readonly confirmService = inject(ConfirmService);
  protected readonly elementRef = inject<ElementRef<HTMLElement>>(ElementRef);

  // eslint-disable-next-line @typescript-eslint/member-ordering
  editForm: TypeSoinFormGroup = this.typeSoinFormService.createTypeSoinFormGroup();

  ngOnInit(): void {
    this.activatedRoute.data.subscribe(({ typeSoin }) => {
      this.typeSoin = typeSoin;
      if (typeSoin) {
        this.updateForm(typeSoin);
      }
    });
  }

  /** Les pièces telles qu'elles seront retenues : sans doublon ni ligne vide. */
  piecesSaisies(): string[] {
    return this.typeSoinFormService.getTypeSoin(this.editForm).piecesRequises ?? [];
  }

  /** À la création, propose un code d'après le libellé, tant que l'agent n'a pas écrit le sien. */
  proposerCode(): void {
    const { code, libelle } = this.editForm.controls;
    if (this.typeSoin || code.dirty) return;
    code.setValue(
      (libelle.value ?? '')
        .normalize('NFD')
        .replace(/[\u0300-\u036f]/g, '')
        .replace(/œ/gi, 'oe')
        .toUpperCase()
        .replace(/[^A-Z0-9]+/g, '_')
        .replace(/^[_0-9]+|_+$/g, '')
        .slice(0, 50),
    );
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
    const typeSoin = this.typeSoinFormService.getTypeSoin(this.editForm);
    this.confirmService
      .confirmerEnregistrement(typeSoin.id === null, typeSoin.id === null ? 'un type de soin' : 'ce type de soin')
      .subscribe(() => {
        this.isSaving.set(true);
        if (typeSoin.id === null) {
          this.subscribeToSaveResponse(this.typeSoinService.create(typeSoin));
        } else {
          this.subscribeToSaveResponse(this.typeSoinService.update(typeSoin));
        }
      });
  }

  protected subscribeToSaveResponse(result: Observable<ITypeSoin | null>): void {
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

  protected updateForm(typeSoin: ITypeSoin): void {
    this.typeSoin = typeSoin;
    this.typeSoinFormService.resetForm(this.editForm, typeSoin);
  }
}
