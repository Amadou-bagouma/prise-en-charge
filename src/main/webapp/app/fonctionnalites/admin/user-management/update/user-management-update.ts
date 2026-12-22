import { ChangeDetectorRef, Component, ElementRef, OnInit, computed, inject, signal } from '@angular/core';
import { ReactiveFormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';

import { FontAwesomeModule } from '@fortawesome/angular-fontawesome';
import { Observable, finalize } from 'rxjs';

import { LANGUAGES } from 'app/config';
import { AlertError } from 'app/shared/alert';
import { ConfirmService } from 'app/shared/confirm';
import { focaliserPremierChampEnErreur } from 'app/shared/formulaire/champ-en-erreur';
import { AlertService } from 'app/core/util/alert.service';
import { DataUtils, FileLoadError } from 'app/core/util/data-util.service';
import { AgentService } from 'app/fonctionnalites/agent/service/agent.service';
import { ProfilService } from 'app/fonctionnalites/profil/service/profil.service';
import { RegionService } from 'app/fonctionnalites/region/service/region.service';
import { Authority } from 'app/shared/jhipster/constants';
import { FindLanguageFromKeyPipe, TranslateDirective } from 'app/shared/language';
import { UserManagementService } from '../service/user-management.service';
import { IUserManagement, NewUserManagement } from '../user-management.model';

import { UserManagementFormGroup, UserManagementFormService } from './user-management-form.service';

@Component({
  selector: 'jhi-user-management-update',
  templateUrl: './user-management-update.html',
  imports: [TranslateDirective, FindLanguageFromKeyPipe, FontAwesomeModule, AlertError, ReactiveFormsModule],
})
export class UserManagementUpdate implements OnInit {
  readonly isSaving = signal(false);

  /** Vrai dès qu'un enregistrement a été tenté sur un formulaire incomplet. */
  readonly saisieIncomplete = signal(false);

  userManagement: IUserManagement | null = null;
  langKeyValues = LANGUAGES;

  protected userManagementService = inject(UserManagementService);
  protected userManagementFormService = inject(UserManagementFormService);
  protected activatedRoute = inject(ActivatedRoute);
  protected readonly confirmService = inject(ConfirmService);
  protected readonly profilService = inject(ProfilService);
  protected readonly agentService = inject(AgentService);
  protected readonly regionService = inject(RegionService);
  protected dataUtils = inject(DataUtils);
  protected alertService = inject(AlertService);
  protected elementRef = inject(ElementRef);
  protected cdr = inject(ChangeDetectorRef);
  // eslint-disable-next-line @typescript-eslint/member-ordering
  readonly profils = this.profilService.profils;
  // eslint-disable-next-line @typescript-eslint/member-ordering
  readonly compareProfil = this.profilService.compareProfil.bind(this.profilService);
  // eslint-disable-next-line @typescript-eslint/member-ordering
  readonly agents = this.agentService.agents;
  // eslint-disable-next-line @typescript-eslint/member-ordering
  readonly compareAgent = this.agentService.compareAgent.bind(this.agentService);
  // eslint-disable-next-line @typescript-eslint/member-ordering
  readonly regions = this.regionService.regions;
  // eslint-disable-next-line @typescript-eslint/member-ordering
  readonly compareRegion = this.regionService.compareRegion.bind(this.regionService);

  // eslint-disable-next-line @typescript-eslint/member-ordering
  editForm: UserManagementFormGroup = this.userManagementFormService.createUserManagementFormGroup();

  /** Le profil et l'agent retenus : la règle de la région dépend des deux. */
  private readonly profilChoisi = signal<IUserManagement['profil']>(null);
  private readonly agentChoisi = signal<IUserManagement['agent']>(null);
  private readonly regionChoisie = signal<IUserManagement['region']>(null);

  /** Un administrateur a une portée nationale : la région ne lui est pas demandée. */
  readonly estAdministrateur = computed(() => (this.profilChoisi()?.authorities ?? []).includes(Authority.ADMIN));

  /** Un compte rattaché à un agent prend la région de la direction de l'agent : on ne la saisit pas. */
  readonly regionReprise = computed(() => !!this.agentChoisi());

  /**
   * Vrai quand il manque la région : le serveur refuserait l'enregistrement, autant le dire avant.
   *
   * Si l'agent choisi n'a pas de direction, le serveur retombe sur la région saisie : ce cas-là ne
   * se voit qu'à l'enregistrement, faute de connaître ici la direction de l'agent.
   */
  readonly regionManquante = computed(() => !this.estAdministrateur() && !this.regionReprise() && !this.regionChoisie());

  ngOnInit(): void {
    // Load the profils used by the profil select - a plain reference-data list, so a single
    // large page (matching the Gestion/Region/Direction picker convention) is enough.
    this.profilService.profilsParams.set({ size: 100 });
    // Les agents proposes au rattachement. Une seule page, large : paginer un choix oblige a
    // chercher un matricule qui se trouve peut-etre a la page suivante, sans le dire.
    this.agentService.agentsParams.set({ size: 500, sort: ['matricule,asc'] });
    this.regionService.regionsParams.set({ size: 100, sort: ['nom,asc'] });
    this.activatedRoute.data.subscribe(({ userManagement }) => {
      this.userManagement = userManagement;
      if (userManagement) {
        this.updateForm(userManagement);
      }
      this.suivreRegion();
    });
  }

  /** Enregistre, ou montre ce qui manque : un bouton grisé ne dirait pas pourquoi il l'est. */
  enregistrer(): void {
    if (this.editForm.invalid || this.regionManquante()) {
      this.editForm.markAllAsTouched();
      this.saisieIncomplete.set(true);
      if (this.editForm.invalid) {
        focaliserPremierChampEnErreur(this.elementRef.nativeElement);
      } else {
        this.elementRef.nativeElement.querySelector('#field_region-recherche')?.focus();
      }
      return;
    }
    this.saisieIncomplete.set(false);
    this.save();
  }

  /** Tient les signaux de la règle de région en accord avec le formulaire. */
  private suivreRegion(): void {
    const { profil, agent, region } = this.editForm.controls;
    const lire = (): void => {
      this.profilChoisi.set(profil.value);
      this.agentChoisi.set(agent.value);
      this.regionChoisie.set(region.value);
    };
    profil.valueChanges.subscribe(lire);
    agent.valueChanges.subscribe(lire);
    region.valueChanges.subscribe(lire);
    lire();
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
    if (this.regionManquante()) {
      return;
    }
    const userManagement = this.userManagementFormService.getUserManagement(this.editForm);
    this.confirmService
      .confirmerEnregistrement(userManagement.id === null, userManagement.id === null ? 'un utilisateur' : 'cet utilisateur')
      .subscribe(() => {
        this.isSaving.set(true);
        if (userManagement.id === null) {
          this.subscribeToSaveResponse(this.userManagementService.create(userManagement as NewUserManagement));
        } else {
          this.subscribeToSaveResponse(this.userManagementService.update(userManagement as IUserManagement));
        }
      });
  }

  protected subscribeToSaveResponse(result: Observable<IUserManagement | null>): void {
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

  protected updateForm(userManagement: IUserManagement): void {
    this.userManagement = userManagement;
    this.userManagementFormService.resetForm(this.editForm, userManagement);
  }
}
