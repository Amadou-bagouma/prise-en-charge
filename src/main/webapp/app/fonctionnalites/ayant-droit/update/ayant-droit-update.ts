import { HttpResponse } from '@angular/common/http';
import { ChangeDetectorRef, Component, ElementRef, OnInit, inject, signal } from '@angular/core';
import { ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';

import { FontAwesomeModule } from '@fortawesome/angular-fontawesome';
import { NgbInputDatepicker } from '@ng-bootstrap/ng-bootstrap/datepicker';
import { TranslatePipe } from '@ngx-translate/core';
import { Observable, catchError, finalize, map, of } from 'rxjs';

import { aujourdhui } from 'app/config/datepicker-format';
import { AlertService } from 'app/core/util/alert.service';
import { DataUtils, FileLoadError } from 'app/core/util/data-util.service';
import { IAgent } from 'app/fonctionnalites/agent/agent.model';
import { AgentService } from 'app/fonctionnalites/agent/service/agent.service';
import { LienParente } from 'app/fonctionnalites/enumerations/lien-parente.model';
import { GROUPES_SANGUINS } from 'app/fonctionnalites/enumerations/groupe-sanguin.model';
import { AlertError } from 'app/shared/alert';
import { ConfirmService } from 'app/shared/confirm';
import { focaliserPremierChampEnErreur } from 'app/shared/formulaire/champ-en-erreur';
import { TranslateDirective } from 'app/shared/language';
import { IAyantDroit } from '../ayant-droit.model';
import { preremplirNomEnfant } from '../nom-enfant';
import { AyantDroitService } from '../service/ayant-droit.service';

import { AyantDroitFormGroup, AyantDroitFormService } from './ayant-droit-form.service';

/** Une grande page demandée d'emblée : celle par défaut du serveur laisserait des agents introuvables. */
const AGENTS_PAR_LISTE = 500;

@Component({
  selector: 'jhi-ayant-droit-update',
  templateUrl: './ayant-droit-update.html',
  imports: [TranslateDirective, TranslatePipe, FontAwesomeModule, AlertError, ReactiveFormsModule, NgbInputDatepicker],
})
export class AyantDroitUpdate implements OnInit {
  readonly isSaving = signal(false);

  /** Vrai dès qu'un enregistrement a été tenté sur un formulaire incomplet. */
  readonly saisieIncomplete = signal(false);

  ayantDroit: IAyantDroit | null = null;
  // « Enfant en charge » n'est plus propose a la saisie. La valeur reste connue pour afficher d'eventuels anciens enregistrements.
  lienParenteValues = Object.keys(LienParente).filter(lien => lien !== 'ENFANT_EN_CHARGE');
  readonly groupeSanguinValues = GROUPES_SANGUINS;
  readonly aujourdhui = aujourdhui();

  agentsSharedCollection = signal<IAgent[]>([]);

  protected dataUtils = inject(DataUtils);
  protected alertService = inject(AlertService);
  protected ayantDroitService = inject(AyantDroitService);
  protected ayantDroitFormService = inject(AyantDroitFormService);
  protected agentService = inject(AgentService);
  protected activatedRoute = inject(ActivatedRoute);
  protected readonly confirmService = inject(ConfirmService);
  protected elementRef = inject(ElementRef);
  protected cdr = inject(ChangeDetectorRef);

  // eslint-disable-next-line @typescript-eslint/member-ordering
  editForm: AyantDroitFormGroup = this.ayantDroitFormService.createAyantDroitFormGroup();

  constructor() {
    // La règle est posée ici et non dans le service de formulaire : le dialogue d'ajout ouvert
    // depuis la fiche d'un agent partage ce service, connaît déjà l'agent et ne le saisit pas.
    this.editForm.controls.agent.addValidators(Validators.required);
    this.editForm.controls.agent.updateValueAndValidity();
  }

  compareAgent = (o1: IAgent | null, o2: IAgent | null): boolean => this.agentService.compareAgent(o1, o2);

  ngOnInit(): void {
    this.activatedRoute.data.subscribe(({ ayantDroit }) => {
      this.ayantDroit = ayantDroit;
      if (ayantDroit) {
        this.updateForm(ayantDroit);
      }

      this.loadRelationshipsOptions();
      this.surveillerCodeSuggere();
      this.surveillerNomEnfant();
    });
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

  /**
   * Recalcule l'aperçu du code dès que l'agent ou le lien change.
   *
   * Uniquement en création : le code d'un ayant droit existant ne se recalcule pas, il
   * l'identifie. Un échec reste silencieux — l'aperçu est un confort, et le serveur attribuera
   * de toute façon le bon code à l'enregistrement.
   */
  private surveillerCodeSuggere(): void {
    const rafraichir = () => {
      if (this.ayantDroit?.id) {
        return;
      }
      const agent = this.editForm.controls.agent.value;
      const lien = this.editForm.controls.lien.value;
      if (!agent?.id || !lien) {
        this.editForm.controls.codeAyantDroit.setValue(null);
        return;
      }
      this.ayantDroitService
        .codeSuggere(agent.id, lien)
        .pipe(catchError(() => of(null)))
        .subscribe(code => this.editForm.controls.codeAyantDroit.setValue(code));
    };
    this.editForm.controls.agent.valueChanges.subscribe(rafraichir);
    this.editForm.controls.lien.valueChanges.subscribe(rafraichir);
    rafraichir();
  }

  /**
   * Pour un enfant, reprend le nom et le prenom de l'agent (voir preremplirNomEnfant). Uniquement en
   * creation : on ne touche pas au nom d'un ayant droit deja enregistre.
   */
  private surveillerNomEnfant(): void {
    if (this.ayantDroit?.id) {
      return;
    }
    let nomPrerempli: string | null = null;
    const appliquer = (): void => {
      const { nom, lien, agent } = this.editForm.controls;
      // L'agent choisi ne porte que son id et son matricule : nom et prenom viennent de la liste chargee.
      const agentComplet = this.agentsSharedCollection().find(a => a.id === agent.value?.id);
      nomPrerempli = preremplirNomEnfant(nom, lien.value, agentComplet, nomPrerempli);
    };
    this.editForm.controls.agent.valueChanges.subscribe(appliquer);
    this.editForm.controls.lien.valueChanges.subscribe(lien => {
      appliquer();
      if (lien === 'ENFANT') {
        this.elementRef.nativeElement.querySelector('#field_prenom')?.focus();
      }
    });
  }

  previousState(): void {
    globalThis.history.back();
  }

  byteSize(base64String: string | null | undefined): string {
    return base64String ? this.dataUtils.byteSize(base64String) : '';
  }

  setFileData(event: Event, field: string, isImage: boolean): void {
    this.dataUtils.loadFileToForm(event, this.editForm, field, isImage).subscribe({
      next: () => this.cdr.markForCheck(),
      error: (err: FileLoadError) =>
        this.alertService.addAlert({
          type: 'danger',
          translationKey: `error.file.${err.key}`,
          translationParams: err.params,
        }),
    });
  }

  clearInputImage(field: string, fieldContentType: string, idInput: string): void {
    this.editForm.patchValue({
      [field]: null,
      [fieldContentType]: null,
    });
    const inputElement = this.elementRef.nativeElement.querySelector(`#${idInput}`);
    if (inputElement) {
      inputElement.value = null;
    }
  }

  save(): void {
    const ayantDroit = this.ayantDroitFormService.getAyantDroit(this.editForm);
    this.confirmService
      .confirmerEnregistrement(ayantDroit.id === null, ayantDroit.id === null ? 'un ayant droit' : 'cet ayant droit')
      .subscribe(() => {
        this.isSaving.set(true);
        if (ayantDroit.id === null) {
          this.subscribeToSaveResponse(this.ayantDroitService.create(ayantDroit));
        } else {
          this.subscribeToSaveResponse(this.ayantDroitService.update(ayantDroit));
        }
      });
  }

  protected subscribeToSaveResponse(result: Observable<IAyantDroit | null>): void {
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

  protected updateForm(ayantDroit: IAyantDroit): void {
    this.ayantDroit = ayantDroit;
    this.ayantDroitFormService.resetForm(this.editForm, ayantDroit);

    this.agentsSharedCollection.update(agents => this.agentService.addAgentToCollectionIfMissing<IAgent>(agents, ayantDroit.agent));
  }

  protected loadRelationshipsOptions(): void {
    this.agentService
      .query({ size: AGENTS_PAR_LISTE, sort: ['matricule,asc'] })
      .pipe(map((res: HttpResponse<IAgent[]>) => res.body ?? []))
      .pipe(map((agents: IAgent[]) => this.agentService.addAgentToCollectionIfMissing<IAgent>(agents, this.ayantDroit?.agent)))
      .subscribe((agents: IAgent[]) => {
        this.agentsSharedCollection.set(agents);
        this.preselectionnerAgent();
      });
  }

  /**
   * Création lancée depuis la fiche d'un agent : l'agent est déjà connu, on ne le redemande pas.
   *
   * L'agent est relu sur le serveur plutôt que cherché dans la liste déroulante : celle-ci ne
   * contient que la première page, et l'agent d'où l'on vient peut très bien ne pas y être.
   *
   * Le rattachement reste modifiable — l'agent arrive comme une proposition, pas comme un
   * verrou —, mais il n'est posé que sur une création, pour ne jamais réécrire en silence le
   * rattachement d'un ayant droit existant.
   */
  private preselectionnerAgent(): void {
    const demande = this.activatedRoute.snapshot.queryParamMap.get('agent');
    if (this.ayantDroit?.id || !demande) {
      return;
    }
    this.agentService.find(Number(demande)).subscribe(agent => {
      if (!agent) {
        return;
      }
      this.agentsSharedCollection.update(agents => this.agentService.addAgentToCollectionIfMissing<IAgent>(agents, agent));
      this.editForm.patchValue({ agent });
    });
  }
}
