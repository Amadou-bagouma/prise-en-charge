import { NgClass } from '@angular/common';
import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';

import { FontAwesomeModule } from '@fortawesome/angular-fontawesome';
import { NgbModal } from '@ng-bootstrap/ng-bootstrap/modal';
import dayjs from 'dayjs/esm';

import { DataUtils } from 'app/core/util/data-util.service';
import { Alert, AlertError } from 'app/shared/alert';
import { HasAnyAuthorityDirective, LienPermisPipe, peutLire, peutOuvrir } from 'app/shared/auth';
import { ConfirmService } from 'app/shared/confirm';
import { FormatMediumDatePipe, FormatMediumDatetimePipe } from 'app/shared/date';
import { STATUTS_AYANT_DROIT, libelleStatut, tonStatut } from 'app/shared/statut/statuts';
import { FinDroitDialog } from 'app/shared/fin-droit/fin-droit-dialog';
import { FinDroitHistorique } from 'app/shared/fin-droit/fin-droit-historique';
import { IFinDroit, TYPES_FIN_DROIT_AYANT_DROIT } from 'app/shared/fin-droit/fin-droit.model';
import { DecisionFinDroit, FinDroitService } from 'app/shared/fin-droit/fin-droit.service';
import { MotifDialog, SaisieMotif } from 'app/shared/fin-droit/motif-dialog';
import { TranslateDirective } from 'app/shared/language';
import { AccountService } from 'app/core/auth/account.service';
import { Action } from 'app/shared/jhipster/actions.constants';
import { Authority } from 'app/shared/jhipster/constants';
import { IAyantDroit } from '../ayant-droit.model';
import { enSaisie, libelleValidation, tonValidation } from '../validation-rattachement';
import { ICarteBeneficiaire } from 'app/fonctionnalites/carte-beneficiaire/carte-beneficiaire.model';
import { CarteBeneficiaireService } from 'app/fonctionnalites/carte-beneficiaire/service/carte-beneficiaire.service';
import { AyantDroitService } from '../service/ayant-droit.service';

@Component({
  selector: 'jhi-ayant-droit-detail',
  templateUrl: './ayant-droit-detail.html',
  imports: [
    LienPermisPipe,
    HasAnyAuthorityDirective,
    NgClass,
    FontAwesomeModule,
    Alert,
    AlertError,
    TranslateDirective,
    RouterLink,
    FormatMediumDatePipe,
    FormatMediumDatetimePipe,
    FinDroitHistorique,
  ],
})
export class AyantDroitDetail {
  readonly ayantDroit = input<IAyantDroit | null>(null);

  /**
   * L'ayant droit tel qu'il doit s'afficher : celui que le serveur vient de rendre, sinon celui
   * qui a été chargé. Voir `AgentDetail.agentAffiche` — une entrée ne se réassigne pas.
   */
  readonly ayantDroitAffiche = computed(() => this.ayantDroitRemplace() ?? this.ayantDroit());

  readonly statutAffiche = computed(() => this.ayantDroitAffiche()?.statut ?? null);

  readonly motifStatut = computed(() => this.ayantDroitAffiche()?.motifStatut ?? null);

  readonly dateStatut = computed(() => this.ayantDroitAffiche()?.dateStatut ?? null);

  /** Vrai quand la situation vient d'une répercussion du statut de l'agent. */
  readonly repercuteDepuisAgent = computed(() => !!this.ayantDroitAffiche()?.statutAvantCascade);

  readonly identite = computed(() => {
    const ayantDroit = this.ayantDroit();
    if (!ayantDroit) {
      return '';
    }
    return [ayantDroit.prenom, ayantDroit.nom].filter(Boolean).join(' ') || (ayantDroit.codeAyantDroit ?? '');
  });

  /** Initiales pour la pastille d'identité, quand l'ayant droit n'a pas de photo. */
  readonly initiales = computed(() => {
    const ayantDroit = this.ayantDroit();
    if (!ayantDroit) {
      return '';
    }
    const prenom = ayantDroit.prenom?.trim().charAt(0) ?? '';
    const nom = ayantDroit.nom?.trim().charAt(0) ?? '';
    return (prenom + nom || ayantDroit.codeAyantDroit?.slice(0, 2) || '').toUpperCase();
  });

  /**
   * Âge en années révolues.
   *
   * C'est l'information qui décide de la couverture d'un enfant : l'afficher évite de compter
   * de tête à partir d'une date de naissance.
   */
  readonly age = computed(() => {
    const date = this.ayantDroit()?.dateNaissance;
    if (!date) {
      return null;
    }
    const annees = dayjs().diff(date, 'year');
    return annees >= 0 ? annees : null;
  });

  readonly statutValidation = computed(() => this.ayantDroitAffiche()?.statutValidation ?? 'EN_SAISIE');

  readonly libelleValidation = computed(() => libelleValidation(this.statutValidation()));

  readonly tonValidation = computed(() => tonValidation(this.statutValidation()));

  /**
   * Qui peut déclarer le rattachement vérifié.
   *
   * C'est le même travail que le contrôle d'un dossier : lire les pièces qui établissent le lien
   * de parenté. Le bouton disparaît une fois la vérification faite — elle ne se refait pas.
   */
  readonly peutValider = computed(
    () => enSaisie(this.statutValidation()) && this.accountService.hasAnyAuthority([Action.AYANT_DROIT_VALIDER, Authority.ADMIN]),
  );

  protected dataUtils = inject(DataUtils);
  protected readonly accountService = inject(AccountService);
  protected readonly carteService = inject(CarteBeneficiaireService);
  protected readonly routeur = inject(Router);

  /**
   * Établir une carte suppose le droit, et un rattachement vérifié.
   *
   * Le serveur refuse de la même manière : une carte atteste d'une couverture, et l'établir sur
   * un rattachement que personne n'a contrôlé reviendrait à attester de ce qu'on ignore.
   */
  readonly peutEtablirCarte = computed(() => {
    const lien = this.ayantDroitAffiche()?.lien;
    const enfant = lien === 'ENFANT' || lien === 'ADOPTE';
    const age = this.age();
    return (
      this.statutValidation() === 'VALIDE' &&
      this.statutAffiche() === 'ACTIF' &&
      (!enfant || age === null || age < this.ageLimite()) &&
      this.accountService.hasAnyAuthority([Action.CARTE_CREER, Authority.ADMIN]) &&
      this.accountService.hasAnyAuthority(Authority.VALIDATEUR_DRH)
    );
  });

  readonly carteEnCours = signal(false);

  /**
   * La carte en cours de validite, s'il y en a une.
   *
   * Chargee a l'ouverture de la fiche : sans elle, l'ecran proposerait d'etablir une carte a qui
   * en a deja une, et le refus n'arriverait qu'apres le geste.
   */
  readonly carteValide = signal<ICarteBeneficiaire | null>(null);
  protected readonly ayantDroitService = inject(AyantDroitService);
  protected readonly modalService = inject(NgbModal);
  protected readonly confirmService = inject(ConfirmService);

  private readonly ayantDroitRemplace = signal<IAyantDroit | null>(null);

  protected readonly finDroitService = inject(FinDroitService);

  readonly finsDroit = signal<IFinDroit[]>([]);

  readonly finDroitProgrammee = computed(() => this.finsDroit().find(f => f.etat === 'PROGRAMMEE') ?? null);

  readonly peutDeciderFinDroit = computed(() => this.accountService.hasAnyAuthority([Action.AYANT_DROIT_CHANGER_STATUT, Authority.ADMIN]));

  readonly peutReintegrer = computed(() => {
    const ayantDroit = this.ayantDroitAffiche();
    const enfant = ayantDroit?.lien === 'ENFANT' || ayantDroit?.lien === 'ADOPTE';
    return (
      !!ayantDroit &&
      this.statutAffiche() !== 'ACTIF' &&
      this.statutAffiche() !== 'DECEDE' &&
      !this.repercuteDepuisAgent() &&
      (!enfant || this.age() === null || this.age()! < this.ageLimite())
    );
  });

  /** Couvert pour lui-même : actif, ou seulement suspendu par répercussion de son agent. */
  readonly couvertEnPropre = computed(
    () =>
      this.statutAffiche() === 'ACTIF' || (this.statutAffiche() !== 'DECEDE' && this.ayantDroitAffiche()?.statutAvantCascade === 'ACTIF'),
  );

  private readonly ageLimite = signal(21);

  /** Pour un enfant encore couvert : le jour où il atteindra l'âge limite. */
  readonly dateLimiteAge = computed(() => {
    const ayantDroit = this.ayantDroitAffiche();
    const enfant = ayantDroit?.lien === 'ENFANT' || ayantDroit?.lien === 'ADOPTE';
    if (!enfant || !ayantDroit.dateNaissance || !this.couvertEnPropre()) {
      return null;
    }
    return ayantDroit.dateNaissance.add(this.ageLimite(), 'year');
  });

  constructor() {
    effect(() => this.chargerFinsDroit(this.ayantDroit()?.id));
    this.finDroitService.ageLimite().subscribe(age => this.ageLimite.set(age));
    // La carte en cours, pour ne pas proposer d'en etablir une a qui en a deja une.
    effect(() => {
      this.ayantDroitAffiche();
      this.chargerCarte();
    });
  }

  libelleStatut(): string {
    return libelleStatut(STATUTS_AYANT_DROIT, this.statutAffiche());
  }

  tonStatut(): string {
    return tonStatut(this.statutAffiche());
  }

  /**
   * Déclare le rattachement vérifié.
   *
   * L'écran est remplacé par ce que rend le serveur, et non par ce que l'on croit avoir fait :
   * c'est lui qui pose la date de vérification.
   */
  validerRattachement(): void {
    const ayantDroit = this.ayantDroitAffiche();
    if (!ayantDroit?.id) {
      return;
    }
    this.confirmService
      .confirmer({
        titre: 'Valider le rattachement',
        message: `Vous confirmez que ${this.identite()} est bien rattaché à son agent.`,
        libelleConfirmer: 'Valider le rattachement',
      })
      .subscribe(() => this.ayantDroitService.valider(ayantDroit.id!).subscribe(misAJour => this.ayantDroitRemplace.set(misAJour)));
  }

  /** Établit la carte de l'ayant droit, puis l'ouvre pour impression. */
  /**
   * Recherche la carte en cours de validite du titulaire.
   *
   * Pas sans le droit de consulter les cartes : le serveur refuserait, et un compte de saisie
   * verrait une erreur a chaque fiche ouverte.
   */
  private chargerCarte(): void {
    const id = this.ayantDroitAffiche()?.id;
    if (!id || !peutLire(this.accountService, 'carte-beneficiaire')) {
      this.carteValide.set(null);
      return;
    }
    this.carteService.query({ 'ayantDroitId.equals': id, size: 20, sort: ['dateFinValidite,desc'] }).subscribe({
      next: reponse => {
        const aujourdhui = dayjs();
        this.carteValide.set(
          (reponse.body ?? []).find(carte => !!carte.dateFinValidite && !carte.dateFinValidite.isBefore(aujourdhui, 'day')) ?? null,
        );
      },
      error: () => this.carteValide.set(null),
    });
  }

  etablirCarte(): void {
    const ayantDroit = this.ayantDroitAffiche();
    if (!ayantDroit?.id || this.carteEnCours()) {
      return;
    }
    this.confirmService
      .confirmer({
        titre: 'Établir la carte bénéficiaire',
        message: `Une nouvelle carte sera créée pour ${this.identite()}. Son numéro et sa période de validité seront attribués automatiquement.`,
        libelleConfirmer: 'Établir la carte',
      })
      .subscribe(() => {
        this.carteEnCours.set(true);
        this.carteService.generer('AYANT_DROIT', ayantDroit.id!).subscribe({
          next: carte => {
            this.carteEnCours.set(false);
            this.carteValide.set(carte);
            void this.routeur.navigate(['/carte-beneficiaire', carte.id, 'view']);
          },
          error: () => this.carteEnCours.set(false),
        });
      });
  }

  deciderFinDroit(): void {
    const ayantDroit = this.ayantDroit();
    if (!ayantDroit?.id) {
      return;
    }
    const lien = this.ayantDroitAffiche()?.lien;
    const enfant = lien === 'ENFANT' || lien === 'ADOPTE';
    const modalRef = this.modalService.open(FinDroitDialog, { size: 'lg', backdrop: 'static' });
    modalRef.componentInstance.intitule = `${this.identite()} — code ${ayantDroit.codeAyantDroit ?? ''}`;
    modalRef.componentInstance.types = TYPES_FIN_DROIT_AYANT_DROIT.filter(t => {
      if (t.valeur === 'DIVORCE') {
        return lien === 'CONJOINT';
      }
      if (t.valeur === 'LIMITE_AGE' || t.valeur === 'MARIAGE') {
        return enfant;
      }
      return true;
    });
    modalRef.closed.subscribe((decision: DecisionFinDroit) => {
      this.finDroitService.deciderPourAyantDroit(ayantDroit.id, decision).subscribe(() => this.rafraichirSituation(ayantDroit.id));
    });
  }

  reintegrer(): void {
    const ayantDroit = this.ayantDroit();
    if (!ayantDroit?.id) {
      return;
    }
    const modalRef = this.modalService.open(MotifDialog, { backdrop: 'static' });
    modalRef.componentInstance.titre = 'Réintégration';
    modalRef.componentInstance.intitule = `${this.identite()} — code ${ayantDroit.codeAyantDroit ?? ''}`;
    modalRef.componentInstance.explication = 'L’ayant droit redevient actif, à condition que son agent le soit.';
    modalRef.componentInstance.action = 'Réintégrer';
    modalRef.closed.subscribe(({ motif }: SaisieMotif) => {
      this.finDroitService.reintegrerAyantDroit(ayantDroit.id, motif).subscribe(() => this.rafraichirSituation(ayantDroit.id));
    });
  }

  annulerFinDroit(finDroit: IFinDroit): void {
    const ayantDroitId = this.ayantDroit()?.id;
    if (!finDroit.id || !ayantDroitId) {
      return;
    }
    const modalRef = this.modalService.open(MotifDialog, { backdrop: 'static' });
    modalRef.componentInstance.titre = 'Annuler la fin de droit';
    modalRef.componentInstance.intitule = `${finDroit.libelleType} — ${finDroit.dateEffet?.format('DD/MM/YYYY') ?? ''}`;
    modalRef.componentInstance.explication = 'Elle ne s’appliquera pas. Elle reste visible dans l’historique, comme annulée.';
    modalRef.componentInstance.action = 'Annuler la fin de droit';
    modalRef.closed.subscribe(({ motif }: SaisieMotif) => {
      this.finDroitService.annuler(finDroit.id!, motif).subscribe(() => this.chargerFinsDroit(ayantDroitId));
    });
  }

  private chargerFinsDroit(ayantDroitId?: number): void {
    if (!ayantDroitId) {
      this.finsDroit.set([]);
      return;
    }
    this.finDroitService.historiqueAyantDroit(ayantDroitId).subscribe(liste => this.finsDroit.set(liste));
  }

  private rafraichirSituation(ayantDroitId: number): void {
    this.ayantDroitService.find(ayantDroitId).subscribe(misAJour => this.ayantDroitRemplace.set(misAJour));
    this.chargerFinsDroit(ayantDroitId);
  }

  previousState(): void {
    globalThis.history.back();
  }

  byteSize(base64String: string): string {
    return this.dataUtils.byteSize(base64String);
  }

  openFile(base64String: string, contentType: string | null | undefined): void {
    this.dataUtils.openFile(base64String, contentType);
  }

  /** La carte à imprimer si elle est validée et que le compte peut l'imprimer, sinon sa fiche. */
  protected lienCarte(carte: ICarteBeneficiaire): (string | number)[] | null {
    const fiche = ['/carte-beneficiaire', carte.id, 'view'];
    const imprime = ['/carte-beneficiaire', carte.id, 'print'];
    if (carte.statutValidation === 'VALIDEE' && peutOuvrir(this.accountService, imprime)) {
      return imprime;
    }
    return peutOuvrir(this.accountService, fiche) ? fiche : null;
  }
}
