import { HttpResponse } from '@angular/common/http';
import { Component, ElementRef, OnInit, computed, inject, signal } from '@angular/core';
import { ReactiveFormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';

import { FontAwesomeModule } from '@fortawesome/angular-fontawesome';
import { TranslatePipe } from '@ngx-translate/core';
import { Observable, finalize, map } from 'rxjs';

import { IAgent } from 'app/fonctionnalites/agent/agent.model';
import { AgentService } from 'app/fonctionnalites/agent/service/agent.service';
import { IAyantDroit } from 'app/fonctionnalites/ayant-droit/ayant-droit.model';
import { AyantDroitService } from 'app/fonctionnalites/ayant-droit/service/ayant-droit.service';
import { AccountService } from 'app/core/auth';
import { PrioriteDemande } from 'app/fonctionnalites/enumerations/priorite-demande.model';
import { TypeBeneficiaire } from 'app/fonctionnalites/enumerations/type-beneficiaire.model';
import { ITypeSoin } from 'app/fonctionnalites/type-soin/type-soin.model';
import { TypeSoinService } from 'app/fonctionnalites/type-soin/service/type-soin.service';
import { IEtablissementSante } from 'app/fonctionnalites/etablissement-sante/etablissement-sante.model';
import { EtablissementSanteService } from 'app/fonctionnalites/etablissement-sante/service/etablissement-sante.service';
import { UserService } from 'app/fonctionnalites/user/service/user.service';
import { IUser } from 'app/fonctionnalites/user/user.model';
import { AlertError } from 'app/shared/alert';
import { ConfirmService } from 'app/shared/confirm';
import { TranslateDirective } from 'app/shared/language';
import { FormatMediumDatePipe } from 'app/shared/date';
import { STATUTS_AGENT, libelleStatut } from 'app/shared/statut/statuts';
import { IDemandePriseEnCharge } from '../demande-prise-en-charge.model';
import { DemandePriseEnChargeService } from '../service/demande-prise-en-charge.service';

import { DemandePriseEnChargeFormGroup, DemandePriseEnChargeFormService } from './demande-prise-en-charge-form.service';

/**
 * Nombre d'entrees demandees pour alimenter une liste deroulante.
 *
 * Suffisamment large pour couvrir les referentiels de l'institution, tout en restant une page :
 * au-dela, c'est une recherche qu'il faudra, pas une liste.
 */
const OPTIONS_PAR_LISTE = 500;

/** Qui saisit une demande choisit parmi les agents de tout le pays : c'est la plus grande page que rende le serveur. */
const AGENTS_PAR_LISTE = 2000;

@Component({
  selector: 'jhi-demande-prise-en-charge-update',
  templateUrl: './demande-prise-en-charge-update.html',
  imports: [TranslateDirective, TranslatePipe, FontAwesomeModule, AlertError, ReactiveFormsModule, FormatMediumDatePipe],
})
export class DemandePriseEnChargeUpdate implements OnInit {
  readonly isSaving = signal(false);

  /** Vrai dès qu'un enregistrement a été tenté sur un formulaire incomplet. */
  readonly saisieIncomplete = signal(false);

  demandePriseEnCharge: IDemandePriseEnCharge | null = null;
  typeBeneficiaireValues = Object.keys(TypeBeneficiaire);
  prioriteDemandeValues = Object.keys(PrioriteDemande);
  /**
   * Les types de soin viennent du referentiel, plus d'une enumeration figee dans le code :
   * l'administration peut en ajouter sans livraison. Seuls les types en service sont proposes.
   */
  readonly typeSoinValues = signal<ITypeSoin[]>([]);

  agentsSharedCollection = signal<IAgent[]>([]);
  ayantDroitsSharedCollection = signal<IAyantDroit[]>([]);

  /**
   * Vrai quand le bénéficiaire est un ayant droit : c'est le seul cas où le champ a un objet.
   *
   * L'agent, lui, reste demandé dans les deux cas — c'est lui qui porte le droit, et c'est de
   * lui que dépendent les ayants droit proposés.
   */
  readonly beneficiaireEstAyantDroit = signal(false);

  /** L'agent retenu dans le formulaire, tel que la liste l'a rapporté (avec sa situation). */
  readonly agentChoisi = signal<IAgent | null>(null);

  /**
   * Vrai quand l'agent retenu n'est pas actif : le serveur refusera la demande, autant le dire
   * dès le choix plutôt qu'après avoir rempli tout le formulaire.
   */
  readonly agentNonActif = computed(() => {
    const statut = this.agentChoisi()?.statut;
    return !!statut && statut !== 'ACTIF';
  });

  readonly libelleSituationAgent = computed(() => libelleStatut(STATUTS_AGENT, this.agentChoisi()?.statut));

  readonly consequenceSituationAgent = computed(() => STATUTS_AGENT.find(o => o.valeur === this.agentChoisi()?.statut)?.consequence ?? '');
  etablissementSantesSharedCollection = signal<IEtablissementSante[]>([]);
  usersSharedCollection = signal<IUser[]>([]);

  protected demandePriseEnChargeService = inject(DemandePriseEnChargeService);
  protected demandePriseEnChargeFormService = inject(DemandePriseEnChargeFormService);
  protected agentService = inject(AgentService);
  protected ayantDroitService = inject(AyantDroitService);
  protected etablissementSanteService = inject(EtablissementSanteService);
  protected readonly typeSoinService = inject(TypeSoinService);
  protected userService = inject(UserService);
  protected accountService = inject(AccountService);
  protected activatedRoute = inject(ActivatedRoute);
  protected readonly router = inject(Router);
  protected readonly confirmService = inject(ConfirmService);
  private readonly element = inject<ElementRef<HTMLElement>>(ElementRef);

  // eslint-disable-next-line @typescript-eslint/member-ordering
  editForm: DemandePriseEnChargeFormGroup = this.demandePriseEnChargeFormService.createDemandePriseEnChargeFormGroup();

  compareAgent = (o1: IAgent | null, o2: IAgent | null): boolean => this.agentService.compareAgent(o1, o2);

  compareAyantDroit = (o1: IAyantDroit | null, o2: IAyantDroit | null): boolean => this.ayantDroitService.compareAyantDroit(o1, o2);

  compareEtablissementSante = (o1: IEtablissementSante | null, o2: IEtablissementSante | null): boolean =>
    this.etablissementSanteService.compareEtablissementSante(o1, o2);

  compareUser = (o1: IUser | null, o2: IUser | null): boolean => this.userService.compareUser(o1, o2);

  ngOnInit(): void {
    this.activatedRoute.data.subscribe(({ demandePriseEnCharge }) => {
      this.demandePriseEnCharge = demandePriseEnCharge;
      if (demandePriseEnCharge) {
        this.updateForm(demandePriseEnCharge);
      } else {
        this.editForm.controls.priorite.setValue('NORMALE');
      }

      this.loadRelationshipsOptions();
      this.surveillerBeneficiaire();
    });
  }

  previousState(): void {
    globalThis.history.back();
  }

  /**
   * Enregistre, ou montre ce qui manque.
   *
   * Un bouton grisé ne dit pas pourquoi il l'est : il reste actif, et un formulaire incomplet
   * révèle ses erreurs puis ramène au premier champ à compléter. Rien n'est envoyé au serveur.
   */
  enregistrer(): void {
    if (this.editForm.invalid) {
      this.editForm.markAllAsTouched();
      this.saisieIncomplete.set(true);
      this.allerAuPremierChampEnErreur();
      return;
    }
    this.saisieIncomplete.set(false);
    this.save();
  }

  save(): void {
    if (this.agentNonActif()) {
      return;
    }
    const demandePriseEnCharge = this.demandePriseEnChargeFormService.getDemandePriseEnCharge(this.editForm);
    this.confirmService
      .confirmerEnregistrement(
        demandePriseEnCharge.id === null,
        demandePriseEnCharge.id === null ? 'une demande de prise en charge' : 'cette demande',
      )
      .subscribe(() => {
        this.isSaving.set(true);
        if (demandePriseEnCharge.id === null) {
          this.subscribeToSaveResponse(this.demandePriseEnChargeService.create(demandePriseEnCharge));
        } else {
          this.subscribeToSaveResponse(this.demandePriseEnChargeService.update(demandePriseEnCharge));
        }
      });
  }

  protected subscribeToSaveResponse(result: Observable<IDemandePriseEnCharge | null>): void {
    result.pipe(finalize(() => this.onSaveFinalize())).subscribe({
      next: demande => this.onSaveSuccess(demande),
      error: () => this.onSaveError(),
    });
  }

  /**
   * Une demande créée s'ouvre sur sa fiche : c'est là que l'on joint les pièces et que l'on
   * soumet. Revenir à la liste obligeait à l'y rechercher pour continuer.
   */
  protected onSaveSuccess(demande: IDemandePriseEnCharge | null): void {
    if (!this.demandePriseEnCharge && demande?.id) {
      this.router.navigate(['/demande-prise-en-charge', demande.id, 'view'], { replaceUrl: true });
      return;
    }
    this.previousState();
  }

  protected onSaveError(): void {
    // Api for inheritance.
  }

  protected onSaveFinalize(): void {
    this.isSaving.set(false);
  }

  protected updateForm(demandePriseEnCharge: IDemandePriseEnCharge): void {
    this.demandePriseEnCharge = demandePriseEnCharge;
    this.demandePriseEnChargeFormService.resetForm(this.editForm, demandePriseEnCharge);

    this.agentsSharedCollection.update(agents =>
      this.agentService.addAgentToCollectionIfMissing<IAgent>(agents, demandePriseEnCharge.agent),
    );
    this.ayantDroitsSharedCollection.update(ayantDroits =>
      this.sortAyantDroitsDescending(
        this.ayantDroitService.addAyantDroitToCollectionIfMissing<IAyantDroit>(ayantDroits, demandePriseEnCharge.ayantDroit),
      ),
    );
    this.etablissementSantesSharedCollection.update(etablissementSantes =>
      this.etablissementSanteService.addEtablissementSanteToCollectionIfMissing<IEtablissementSante>(
        etablissementSantes,
        demandePriseEnCharge.etablissementSante,
      ),
    );
    this.usersSharedCollection.update(users =>
      this.userService.addUserToCollectionIfMissing<IUser>(users, demandePriseEnCharge.gestionnaireCreateur, demandePriseEnCharge.assigneA),
    );
  }

  protected loadRelationshipsOptions(): void {
    // Les types deja portes par la demande sont conserves meme s'ils ont ete retires du
    // service depuis : on n'efface pas en silence ce qu'un dossier a enregistre.
    this.typeSoinService.actifs().subscribe(actifs => {
      const dejaChoisis = this.demandePriseEnCharge?.typeSoins ?? [];
      const manquants = dejaChoisis.filter(choisi => !actifs.some(actif => actif.id === choisi.id));
      this.typeSoinValues.set([...actifs, ...manquants]);
    });

    // Les listes deroulantes demandent explicitement une grande page : `query()` sans parametre
    // ne rend que la premiere page du serveur, et les agents au-dela n'apparaissaient nulle part
    // — impossible d'ouvrir un dossier a leur nom, sans que rien ne le signale.
    this.agentService
      .query({ size: AGENTS_PAR_LISTE, sort: ['matricule,asc'], sansPhoto: true })
      .pipe(map((res: HttpResponse<IAgent[]>) => res.body ?? []))
      .pipe(map((agents: IAgent[]) => this.agentService.addAgentToCollectionIfMissing<IAgent>(agents, this.demandePriseEnCharge?.agent)))
      .subscribe((agents: IAgent[]) => this.agentsSharedCollection.set(agents));

    this.etablissementSanteService
      .query({ size: OPTIONS_PAR_LISTE, sort: ['nom,asc'] })
      .pipe(map((res: HttpResponse<IEtablissementSante[]>) => res.body ?? []))
      .pipe(
        map((etablissementSantes: IEtablissementSante[]) =>
          this.etablissementSanteService.addEtablissementSanteToCollectionIfMissing<IEtablissementSante>(
            etablissementSantes,
            this.demandePriseEnCharge?.etablissementSante,
          ),
        ),
      )
      .subscribe((etablissementSantes: IEtablissementSante[]) => this.etablissementSantesSharedCollection.set(etablissementSantes));

    this.userService
      .query({ size: OPTIONS_PAR_LISTE, sort: ['login,asc'] })
      .pipe(map((res: HttpResponse<IUser[]>) => res.body ?? []))
      .pipe(
        map((users: IUser[]) =>
          this.userService.addUserToCollectionIfMissing<IUser>(
            users,
            this.demandePriseEnCharge?.gestionnaireCreateur,
            this.demandePriseEnCharge?.assigneA,
          ),
        ),
      )
      .subscribe((users: IUser[]) => {
        this.usersSharedCollection.set(users);
        this.setGestionnaireCreateurFromCurrentUser(users);
      });
  }

  protected setGestionnaireCreateurFromCurrentUser(users: IUser[]): void {
    if (this.demandePriseEnCharge) {
      return;
    }
    const currentLogin = this.accountService.account()?.login;
    const currentUser = users.find(user => user.login === currentLogin);
    if (currentUser) {
      this.editForm.patchValue({ gestionnaireCreateur: currentUser });
    }
  }

  protected sortAyantDroitsDescending(ayantDroits: IAyantDroit[]): IAyantDroit[] {
    return [...ayantDroits].sort((a, b) => `${b.nom ?? ''} ${b.prenom ?? ''}`.localeCompare(`${a.nom ?? ''} ${a.prenom ?? ''}`));
  }

  /** Les pièces exigées par les soins cochés, annoncées dès la saisie. */
  piecesAPrevoir(): string[] {
    const choisis = this.editForm.controls.typeSoins.value ?? [];
    return [...new Set(choisis.flatMap(typeSoin => typeSoin.piecesRequises ?? []))];
  }

  isTypeSoinChecked(typeSoin: ITypeSoin): boolean {
    return (this.editForm.controls.typeSoins.value ?? []).some(choisi => choisi.id === typeSoin.id);
  }

  toggleTypeSoin(typeSoin: ITypeSoin, checked: boolean): void {
    const current = this.editForm.controls.typeSoins.value ?? [];
    const next = checked ? [...current, typeSoin] : current.filter(choisi => choisi.id !== typeSoin.id);
    this.editForm.controls.typeSoins.setValue(next);
    this.editForm.controls.typeSoins.markAsDirty();
  }

  /** Les champs obligatoires dans l'ordre de l'écran ; un sélecteur est doublé par son champ de recherche. */
  private allerAuPremierChampEnErreur(): void {
    const { typeBeneficiaire, agent, typeSoins, priorite } = this.editForm.controls;
    const champs: [boolean, string][] = [
      [typeBeneficiaire.invalid, '#field_typeBeneficiaire input'],
      [agent.invalid, '#field_agent-recherche, #field_agent'],
      [typeSoins.invalid, '#field_typeSoins input'],
      [priorite.invalid, '#field_priorite-recherche, #field_priorite'],
    ];
    const selecteur = champs.find(([enErreur]) => enErreur)?.[1];
    if (selecteur) {
      this.element.nativeElement.querySelector<HTMLElement>(selecteur)?.focus();
    }
  }

  /**
   * Tient le champ « ayant droit » en accord avec le type de bénéficiaire et l'agent retenu.
   *
   * Le champ est vidé dès qu'il perd son objet : le laisser rempli ferait enregistrer un
   * rattachement que l'écran n'affiche plus, et que personne ne pourrait donc corriger.
   */
  private surveillerBeneficiaire(): void {
    const typeCtrl = this.editForm.controls.typeBeneficiaire;
    const agentCtrl = this.editForm.controls.agent;

    const reagir = (): void => {
      this.agentChoisi.set(agentCtrl.value ?? null);
      const estAyantDroit = typeCtrl.value === 'AYANT_DROIT';
      this.beneficiaireEstAyantDroit.set(estAyantDroit);
      if (!estAyantDroit) {
        this.editForm.controls.ayantDroit.setValue(null);
        this.ayantDroitsSharedCollection.set([]);
        return;
      }
      this.chargerAyantsDroitDeLAgent(agentCtrl.value?.id);
    };

    typeCtrl.valueChanges.subscribe(reagir);
    agentCtrl.valueChanges.subscribe(() => {
      // Changer d'agent invalide l'ayant droit déjà choisi : il appartient à l'agent précédent.
      if (this.beneficiaireEstAyantDroit()) {
        this.editForm.controls.ayantDroit.setValue(null);
      }
      reagir();
    });
    reagir();
  }

  /**
   * Ne propose que les ayants droit de l'agent retenu.
   *
   * Sans agent, la liste reste vide plutôt que de montrer tout le monde : proposer les ayants
   * droit de l'institution entière permettrait d'ouvrir un dossier au nom d'un enfant rattaché
   * à quelqu'un d'autre.
   */
  private chargerAyantsDroitDeLAgent(agentId?: number): void {
    if (!agentId) {
      this.ayantDroitsSharedCollection.set([]);
      return;
    }
    this.ayantDroitService
      .query({ 'agentId.equals': agentId, size: 100, sort: ['nom,asc', 'prenom,asc'] })
      .pipe(map((res: HttpResponse<IAyantDroit[]>) => res.body ?? []))
      .pipe(
        map((ayantDroits: IAyantDroit[]) =>
          this.ayantDroitService.addAyantDroitToCollectionIfMissing<IAyantDroit>(ayantDroits, this.demandePriseEnCharge?.ayantDroit),
        ),
      )
      .subscribe((ayantDroits: IAyantDroit[]) => this.ayantDroitsSharedCollection.set(ayantDroits));
  }
}
