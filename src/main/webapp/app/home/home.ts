import { Component, computed, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';

import { FontAwesomeModule } from '@fortawesome/angular-fontawesome';
import { IconProp } from '@fortawesome/fontawesome-svg-core';

import { AccountService } from 'app/core/auth';
import { ChargeTravailService } from 'app/layouts/charge-travail.service';
import { voitBeneficiaires, voitReferentiel } from 'app/shared/auth';
import { Action } from 'app/shared/jhipster/actions.constants';
import { Authority } from 'app/shared/jhipster/constants';
import { StatutDemande } from 'app/fonctionnalites/enumerations/statut-demande.model';
import { Squelette } from 'app/shared/squelette';
import { PilotageDemandesService } from './pilotage-demandes.service';

interface RaccourciAccueil {
  route: string;
  titre: string;
  description: string;
  icone: IconProp;
  couleur: string;
}

@Component({
  selector: 'jhi-home',
  templateUrl: './home.html',
  styleUrl: './home.scss',
  imports: [Squelette, RouterLink, FontAwesomeModule],
})
export default class Home {
  private readonly accountService = inject(AccountService);
  readonly chargeTravail = inject(ChargeTravailService);
  readonly pilotageDemandes = inject(PilotageDemandesService);
  readonly periodePilotage = signal(30);
  readonly libellesStatut: Partial<Record<StatutDemande, string>> = {
    [StatutDemande.EN_SAISIE]: 'En saisie',
    [StatutDemande.EN_VERIFICATION_RH]: 'Vérification RH',
    [StatutDemande.NOUVELLE]: 'Nouvelle',
    [StatutDemande.EN_ATTENTE_PIECES]: 'En attente de pièces',
    [StatutDemande.A_TRAITER]: 'À traiter',
    [StatutDemande.EN_COURS_TRAITEMENT]: 'En cours de traitement',
    [StatutDemande.EN_ATTENTE_AVIS_MEDICAL]: 'En attente d’avis médical',
    [StatutDemande.EN_ATTENTE_DECISION]: 'En attente de décision',
    [StatutDemande.EN_ATTENTE_VALIDATION_DRH]: 'Validation DRH',
    [StatutDemande.EN_ATTENTE_VALIDATION_INFIRMERIE]: 'Validation infirmerie',
    [StatutDemande.RETOURNEE]: 'Retournée',
    [StatutDemande.VALIDEE]: 'Validée',
    [StatutDemande.REJETEE]: 'Rejetée',
    [StatutDemande.EXPIREE]: 'Expirée',
    [StatutDemande.ANNULEE]: 'Annulée',
    [StatutDemande.CLOTUREE]: 'Clôturée',
  };
  // eslint-disable-next-line @typescript-eslint/member-ordering
  public readonly account = this.accountService.account;
  readonly peutVoirDemandes = computed(() => this.a(Action.DEMANDE_CONSULTER));
  readonly peutVoirTaches = computed(() => this.a(Action.TACHE_CONSULTER));
  readonly peutVoirNotifications = computed(() => this.a(Action.NOTIFICATION_CONSULTER));
  readonly raccourcis = computed<RaccourciAccueil[]>(() => {
    const raccourcis: RaccourciAccueil[] = [];
    // Bénéficiaires et établissements suivent l'ouverture de leur module : un gestionnaire, qui
    // ne les lit que pour choisir l'assuré d'une demande, n'y trouverait qu'un refus.
    const ajouter = (droits: string[], route: string, titre: string, description: string, icone: IconProp, couleur: string): void => {
      if (droits.length && this.a(...droits)) raccourcis.push({ route, titre, description, icone, couleur });
    };

    ajouter(
      [Action.DEMANDE_CONSULTER],
      '/demande-prise-en-charge',
      'Demandes de prise en charge',
      'Consultez les dossiers et leur avancement.',
      'clipboard-list',
      'accueil-carte__icone--bleu',
    );
    ajouter([Action.TACHE_CONSULTER], '/tache', 'Tâches', 'Retrouvez les éléments à traiter.', 'tasks', 'accueil-carte__icone--ambre');
    ajouter(
      [Action.BOITE_CONSULTER],
      '/boite-reception',
      'Boîte de réception',
      'Consultez les dossiers transmis à votre profil.',
      'inbox',
      'accueil-carte__icone--bleu',
    );
    ajouter(
      [Action.NOTIFICATION_CONSULTER],
      '/notification',
      'Notifications',
      'Consultez les avis récents de l’application.',
      'bell',
      'accueil-carte__icone--ambre',
    );
    ajouter(
      voitBeneficiaires(this.accountService) ? [Action.AGENT_CONSULTER] : [],
      '/agent',
      'Agents',
      'Recherchez les agents et consultez leurs fiches.',
      'users',
      'accueil-carte__icone--bleu',
    );
    ajouter(
      voitBeneficiaires(this.accountService) ? [Action.AYANT_DROIT_CONSULTER] : [],
      '/ayant-droit',
      'Ayants droit',
      'Suivez les bénéficiaires rattachés à un agent.',
      'user-plus',
      'accueil-carte__icone--vert',
    );
    ajouter(
      voitBeneficiaires(this.accountService) ? [Action.CARTE_CONSULTER, Action.CARTE_VALIDER_DRH_1, Action.CARTE_VALIDER_DRH_2] : [],
      '/carte-beneficiaire',
      'Cartes bénéficiaires',
      'Consultez les cartes et leur circuit de validation.',
      'id-card',
      'accueil-carte__icone--vert',
    );
    ajouter(
      [Action.PIECE_CONSULTER],
      '/piece-justificative',
      'Pièces justificatives',
      'Retrouvez les documents associés aux dossiers.',
      'file-medical',
      'accueil-carte__icone--rouge',
    );
    ajouter(
      voitReferentiel(this.accountService) ? [Action.REFERENTIEL_CONSULTER] : [],
      '/etablissement-sante',
      'Établissements de santé',
      'Consultez les établissements du référentiel.',
      'hospital',
      'accueil-carte__icone--bleu',
    );
    return raccourcis;
  });

  constructor() {
    if (this.peutVoirDemandes()) {
      this.pilotageDemandes.charger(this.periodePilotage());
    }
  }

  private readonly router = inject(Router);

  login(): void {
    this.router.navigate(['/login']);
  }

  changerPeriodePilotage(event: Event): void {
    const jours = Number((event.target as HTMLSelectElement).value);
    if (![30, 90, 365].includes(jours)) {
      return;
    }
    this.periodePilotage.set(jours);
    this.pilotageDemandes.charger(jours);
  }

  largeurStatut(nombre: number): number {
    const total = this.pilotageDemandes.total();
    return total === 0 ? 0 : (nombre / total) * 100;
  }

  filtresEcheanceDepassee(): Record<string, string | string[]> {
    return {
      'dateEcheance.lessThan': new Date().toISOString(),
      'statut.in': STATUTS_OUVERTS,
    };
  }

  filtresEcheanceProche(): Record<string, string | string[]> {
    const maintenant = new Date();
    return {
      'dateEcheance.greaterThanOrEqual': maintenant.toISOString(),
      'dateEcheance.lessThanOrEqual': new Date(maintenant.getTime() + 3 * 24 * 60 * 60 * 1000).toISOString(),
      'statut.in': STATUTS_OUVERTS,
    };
  }

  private a(...droits: string[]): boolean {
    return this.accountService.hasAnyAuthority([...droits, Authority.ADMIN]);
  }
}

const STATUTS_TERMINAUX = [
  StatutDemande.VALIDEE,
  StatutDemande.REJETEE,
  StatutDemande.EXPIREE,
  StatutDemande.ANNULEE,
  StatutDemande.CLOTUREE,
];
const STATUTS_OUVERTS = Object.values(StatutDemande).filter(statut => !STATUTS_TERMINAUX.includes(statut));
