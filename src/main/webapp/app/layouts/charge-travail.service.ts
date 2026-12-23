import { HttpClient } from '@angular/common/http';
import { Service, inject, signal } from '@angular/core';

import { Observable, Subscription, forkJoin, of } from 'rxjs';
import { catchError } from 'rxjs/operators';

import { serverApiUrl } from 'app/config';
import { AccountService } from 'app/core/auth';
import { Action } from 'app/shared/jhipster/actions.constants';
import { Authority } from 'app/shared/jhipster/constants';
import { StatutDemande } from 'app/fonctionnalites/enumerations/statut-demande.model';

const STATUTS_TERMINAUX = [
  StatutDemande.VALIDEE,
  StatutDemande.REJETEE,
  StatutDemande.EXPIREE,
  StatutDemande.ANNULEE,
  StatutDemande.CLOTUREE,
];
const STATUTS_OUVERTS = Object.values(StatutDemande).filter(statut => !STATUTS_TERMINAUX.includes(statut));

/**
 * Charge de travail du jour, affichée en compteurs dans la navigation.
 *
 * Les trois compteurs répondent à « qu'est-ce qui m'attend » :
 * - les demandes en attente de MON étape de validation (pour un validateur), ou mes demandes
 *   retournées à corriger (pour un gestionnaire) ;
 * - mes tâches encore ouvertes ;
 * - mes notifications non lues.
 *
 * Le backend restreint déjà tâches et notifications à l'utilisateur courant, et les demandes
 * à son périmètre : les comptes reflètent donc ce que l'agent peut réellement traiter.
 *
 * Un compteur périmé fait perdre confiance dans tout le reste : ils sont rafraîchis à chaque
 * changement d'écran (voir Navbar).
 */
@Service()
export class ChargeTravailService {
  readonly demandes = signal<number | undefined>(undefined);
  readonly taches = signal<number | undefined>(undefined);
  readonly notifications = signal<number | undefined>(undefined);
  readonly demandesEcheanceDepassee = signal<number | undefined>(undefined);
  readonly demandesEcheanceProche = signal<number | undefined>(undefined);

  /** Faux jusqu'à la première réponse : l'accueil montre alors la place des compteurs, et non un tiret. */
  readonly recue = signal(false);

  private readonly http = inject(HttpClient);
  private readonly accountService = inject(AccountService);
  private lecture?: Subscription;

  rafraichir(): void {
    // Un écran quitté avant la réponse n'a plus besoin de ses compteurs : le suivant relit les siens.
    this.lecture?.unsubscribe();
    if (!this.accountService.account()) {
      return;
    }

    const statutsAttendus = this.statutsQuiMAttendent();
    const maintenant = new Date();
    const dansTroisJours = new Date(maintenant.getTime() + 3 * 24 * 60 * 60 * 1000);

    this.lecture = forkJoin({
      demandes: this.compter(
        Action.DEMANDE_CONSULTER,
        'demande-prise-en-charges',
        statutsAttendus.length ? { 'statut.in': statutsAttendus } : {},
      ),
      taches: this.compter(Action.TACHE_CONSULTER, 'taches', { 'statut.in': ['A_FAIRE', 'EN_COURS', 'EN_ATTENTE'] }),
      // Le meme perimetre que la boite de reception : mes notifications, pas celles de tous.
      notifications: this.compter(Action.NOTIFICATION_CONSULTER, 'notifications', { mesNotifications: 'true', 'lu.equals': 'false' }),
      demandesEcheanceDepassee: this.compter(Action.DEMANDE_CONSULTER, 'demande-prise-en-charges', {
        'dateEcheance.lessThan': maintenant.toISOString(),
        'statut.in': STATUTS_OUVERTS,
      }),
      demandesEcheanceProche: this.compter(Action.DEMANDE_CONSULTER, 'demande-prise-en-charges', {
        'dateEcheance.greaterThanOrEqual': maintenant.toISOString(),
        'dateEcheance.lessThanOrEqual': dansTroisJours.toISOString(),
        'statut.in': STATUTS_OUVERTS,
      }),
    }).subscribe(comptes => {
      this.recue.set(true);
      this.demandes.set(comptes.demandes);
      this.taches.set(comptes.taches);
      this.notifications.set(comptes.notifications);
      this.demandesEcheanceDepassee.set(comptes.demandesEcheanceDepassee);
      this.demandesEcheanceProche.set(comptes.demandesEcheanceProche);
    });
  }

  /**
   * Les statuts sur lesquels l'agent courant a la main, dans l'ordre du circuit :
   * infirmerie, puis contrôle RH, puis DRH.
   */
  private statutsQuiMAttendent(): string[] {
    const statuts: string[] = [];
    if (this.accountService.hasAnyAuthority(Authority.VALIDATEUR_INFIRMERIE)) {
      statuts.push('EN_ATTENTE_VALIDATION_INFIRMERIE');
    }
    if (this.accountService.hasAnyAuthority(Authority.VERIFICATEUR_RH)) {
      statuts.push('EN_VERIFICATION_RH');
    }
    if (this.accountService.hasAnyAuthority(Authority.VALIDATEUR_DRH)) {
      statuts.push('EN_ATTENTE_VALIDATION_DRH');
    }
    // Un gestionnaire sans rôle de validation suit ce qui lui revient à corriger.
    if (statuts.length === 0) {
      statuts.push('RETOURNEE');
    }
    return statuts;
  }

  /**
   * Un compteur indisponible ne casse pas la navigation : il reste simplement vide.
   *
   * Sans le droit de lecture, rien n'est demandé : le serveur refuserait à chaque changement d'écran,
   * l'agent lirait « Opération impossible » sans avoir rien tenté, et le compte serait relu à chaque refus.
   */
  private compter(droit: Action, ressource: string, params: Record<string, string | string[]>): Observable<number | undefined> {
    if (!this.accountService.hasAnyAuthority([droit, Authority.ADMIN])) {
      return of(undefined);
    }
    return this.http
      .get<number>(`${serverApiUrl}api/${ressource}/count`, { params })
      .pipe(catchError(() => of(undefined as number | undefined)));
  }
}
