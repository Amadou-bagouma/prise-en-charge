import { HttpResponse } from '@angular/common/http';
import { ChangeDetectorRef, Component, ElementRef, OnInit, inject, signal } from '@angular/core';
import { ReactiveFormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';

import { FontAwesomeModule } from '@fortawesome/angular-fontawesome';
import { TranslatePipe } from '@ngx-translate/core';
import { NgbInputDatepicker } from '@ng-bootstrap/ng-bootstrap/datepicker';
import { Observable, finalize, map } from 'rxjs';

import { aujourdhui } from 'app/config/datepicker-format';
import { DataUtils, FileLoadError } from 'app/core/util/data-util.service';
import { AlertService } from 'app/core/util/alert.service';
import { IDirection } from 'app/fonctionnalites/direction/direction.model';
import { DirectionService } from 'app/fonctionnalites/direction/service/direction.service';
import { IFonction } from 'app/fonctionnalites/fonction/fonction.model';
import { FonctionService } from 'app/fonctionnalites/fonction/service/fonction.service';
import { GroupeAgent } from 'app/fonctionnalites/enumerations/groupe-agent.model';
import { GROUPES_SANGUINS } from 'app/fonctionnalites/enumerations/groupe-sanguin.model';
import { Sexe } from 'app/fonctionnalites/enumerations/sexe.model';
import { IGestion } from 'app/fonctionnalites/gestion/gestion.model';
import { GestionService } from 'app/fonctionnalites/gestion/service/gestion.service';
import { AlertError } from 'app/shared/alert';
import { ConfirmService } from 'app/shared/confirm';
import { focaliserPremierChampEnErreur } from 'app/shared/formulaire/champ-en-erreur';
import { TranslateDirective } from 'app/shared/language';
import { IAgent, neUnPremierJanvier } from '../agent.model';
import { AgentService } from '../service/agent.service';

import { AgentFormGroup, AgentFormService } from './agent-form.service';

@Component({
  selector: 'jhi-agent-update',
  templateUrl: './agent-update.html',
  imports: [TranslateDirective, TranslatePipe, FontAwesomeModule, AlertError, ReactiveFormsModule, NgbInputDatepicker],
})
export class AgentUpdate implements OnInit {
  readonly isSaving = signal(false);

  /** Vrai dès qu'un enregistrement a été tenté sur un formulaire incomplet. */
  readonly saisieIncomplete = signal(false);

  agent: IAgent | null = null;
  sexeValues = Object.keys(Sexe);
  groupeAgentValues = Object.keys(GroupeAgent);
  readonly groupeSanguinValues = GROUPES_SANGUINS;
  readonly aujourdhui = aujourdhui();
  protected readonly neUnPremierJanvier = neUnPremierJanvier;

  directionsSharedCollection = signal<IDirection[]>([]);
  gestionsSharedCollection = signal<IGestion[]>([]);
  fonctionsSharedCollection = signal<IFonction[]>([]);

  protected dataUtils = inject(DataUtils);
  protected alertService = inject(AlertService);
  protected agentService = inject(AgentService);
  protected agentFormService = inject(AgentFormService);
  protected directionService = inject(DirectionService);
  protected gestionService = inject(GestionService);
  protected fonctionService = inject(FonctionService);
  protected activatedRoute = inject(ActivatedRoute);
  protected readonly confirmService = inject(ConfirmService);
  protected elementRef = inject(ElementRef);
  protected cdr = inject(ChangeDetectorRef);

  // eslint-disable-next-line @typescript-eslint/member-ordering
  editForm: AgentFormGroup = this.agentFormService.createAgentFormGroup();

  compareDirection = (o1: IDirection | null, o2: IDirection | null): boolean => this.directionService.compareDirection(o1, o2);

  compareGestion = (o1: IGestion | null, o2: IGestion | null): boolean => this.gestionService.compareGestion(o1, o2);

  compareFonction = (o1: IFonction | null, o2: IFonction | null): boolean => this.fonctionService.compareFonction(o1, o2);

  ngOnInit(): void {
    this.activatedRoute.data.subscribe(({ agent }) => {
      this.agent = agent;
      if (agent) {
        this.updateForm(agent);
      }

      this.loadRelationshipsOptions();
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
    const agent = this.agentFormService.getAgent(this.editForm);
    this.confirmService.confirmerEnregistrement(agent.id === null, agent.id === null ? 'un agent' : 'cet agent').subscribe(() => {
      this.isSaving.set(true);
      if (agent.id === null) {
        this.subscribeToSaveResponse(this.agentService.create(agent));
      } else {
        this.subscribeToSaveResponse(this.agentService.update(agent));
      }
    });
  }

  protected subscribeToSaveResponse(result: Observable<IAgent | null>): void {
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

  protected updateForm(agent: IAgent): void {
    this.agent = agent;
    this.agentFormService.resetForm(this.editForm, agent);

    this.directionsSharedCollection.update(directions =>
      this.directionService.addDirectionToCollectionIfMissing<IDirection>(directions, agent.direction),
    );
    this.gestionsSharedCollection.update(gestions =>
      this.gestionService.addGestionToCollectionIfMissing<IGestion>(gestions, agent.gestion),
    );
    this.fonctionsSharedCollection.update(fonctions =>
      this.fonctionService.addFonctionToCollectionIfMissing<IFonction>(fonctions, agent.fonction),
    );
  }

  protected loadRelationshipsOptions(): void {
    this.directionService
      .query({ size: 1000, sort: ['nom,asc'] })
      .pipe(map((res: HttpResponse<IDirection[]>) => res.body ?? []))
      .pipe(
        map((directions: IDirection[]) =>
          this.directionService.addDirectionToCollectionIfMissing<IDirection>(directions, this.agent?.direction),
        ),
      )
      .subscribe((directions: IDirection[]) => this.directionsSharedCollection.set(directions));

    this.gestionService
      .query({ size: 1000, sort: ['nom,asc'] })
      .pipe(map((res: HttpResponse<IGestion[]>) => res.body ?? []))
      .pipe(map((gestions: IGestion[]) => this.gestionService.addGestionToCollectionIfMissing<IGestion>(gestions, this.agent?.gestion)))
      .subscribe((gestions: IGestion[]) => this.gestionsSharedCollection.set(gestions));

    // Toute la liste, par ordre alphabetique : la page par defaut (20) en laisserait de cote.
    this.fonctionService
      .query({ size: 1000, sort: ['libelle,asc'] })
      .pipe(map((res: HttpResponse<IFonction[]>) => res.body ?? []))
      .pipe(
        map((fonctions: IFonction[]) => this.fonctionService.addFonctionToCollectionIfMissing<IFonction>(fonctions, this.agent?.fonction)),
      )
      .subscribe((fonctions: IFonction[]) => this.fonctionsSharedCollection.set(fonctions));
  }
}
