import { Pipe, PipeTransform, inject } from '@angular/core';

import { CanActivateFn, Router } from '@angular/router';

import { map } from 'rxjs';

import { AccountService } from 'app/core/auth';
import { Action } from 'app/shared/jhipster/actions.constants';
import { Authority } from 'app/shared/jhipster/constants';
import { voitBeneficiaires } from './beneficiaires-visible';
import { voitReferentiel } from './referentiel-visible';

/**
 * Les droits qui ouvrent chaque rubrique, tels que le serveur les exige pour la lire.
 *
 * `droits-contrat.spec.ts` compare cette table aux contrôleurs et aux routes : un droit changé
 * d'un seul côté fait échouer les tests.
 */
export const DROITS_DE_LECTURE: Record<string, string[]> = {
  agent: [Action.AGENT_CONSULTER, Authority.ADMIN],
  'ayant-droit': [Action.AYANT_DROIT_CONSULTER, Authority.ADMIN],
  'carte-beneficiaire': [Action.CARTE_CONSULTER, Action.CARTE_VALIDER_DRH_1, Action.CARTE_VALIDER_DRH_2, Authority.ADMIN],
  'demande-prise-en-charge': [Action.DEMANDE_CONSULTER, Authority.ADMIN],
  'piece-justificative': [Action.PIECE_CONSULTER, Authority.ADMIN],
  'historique-action': [Action.HISTORIQUE_CONSULTER, Authority.ADMIN],
  notification: [Action.NOTIFICATION_CONSULTER, Authority.ADMIN],
  tache: [Action.TACHE_CONSULTER, Authority.ADMIN],
  'etablissement-sante': [Action.REFERENTIEL_CONSULTER, Authority.ADMIN],
  'type-soin': [Action.REFERENTIEL_CONSULTER, Authority.ADMIN],
  direction: [Action.REFERENTIEL_CONSULTER, Authority.ADMIN],
  gestion: [Action.REFERENTIEL_CONSULTER, Authority.ADMIN],
  fonction: [Action.REFERENTIEL_CONSULTER, Authority.ADMIN],
  region: [Action.REFERENTIEL_CONSULTER, Authority.ADMIN],
  profil: [Authority.ADMIN],
};

/** Les rubriques d'un module réservé : lire leurs données ne suffit pas à en ouvrir les écrans. */
const MODULES: Record<string, (accountService: AccountService) => boolean> = {
  agent: voitBeneficiaires,
  'ayant-droit': voitBeneficiaires,
  'carte-beneficiaire': voitBeneficiaires,
  'etablissement-sante': voitReferentiel,
  'type-soin': voitReferentiel,
  direction: voitReferentiel,
  gestion: voitReferentiel,
  fonction: voitReferentiel,
  region: voitReferentiel,
};

type Lien = string | readonly unknown[];

/** Vrai si le compte peut lire les données de la rubrique : sinon, inutile de les demander au serveur. */
export function peutLire(accountService: AccountService, rubrique: string): boolean {
  return accountService.hasAnyAuthority(DROITS_DE_LECTURE[rubrique]);
}

/** Vrai si le lien mène à un écran que le compte peut ouvrir ; un écran absent de la table n'est pas filtré. */
export function peutOuvrir(accountService: AccountService, lien: Lien): boolean {
  const segments = (typeof lien === 'string' ? [lien] : lien).join('/').split('/').filter(Boolean);
  const [rubrique] = segments;
  if (!(rubrique in DROITS_DE_LECTURE)) {
    return true;
  }
  if (rubrique === 'carte-beneficiaire' && segments.at(-1) === 'print') {
    return voitBeneficiaires(accountService) && accountService.hasAnyAuthority([Action.CARTE_IMPRIMER, Authority.ADMIN]);
  }
  return peutLire(accountService, rubrique) && (!(rubrique in MODULES) || MODULES[rubrique](accountService));
}

/** Un compte borné à son espace personnel imprime sa carte, pas celles de sa région : le serveur le refuse. */
export function peutImprimerRegion(accountService: AccountService): boolean {
  return (
    accountService.hasAnyAuthority(Authority.ADMIN) ||
    (accountService.hasAnyAuthority(Action.CARTE_IMPRIMER) &&
      (!accountService.hasAnyAuthority(Action.ESPACE_AGENT) ||
        accountService.hasAnyAuthority([Authority.VERIFICATEUR_RH, Authority.VALIDATEUR_DRH, Authority.VALIDATEUR_INFIRMERIE])))
  );
}

/** Ferme l'impression par région à qui ne peut pas l'obtenir, même en tapant l'adresse. */
export const impressionRegionGuard: CanActivateFn = () => {
  const accountService = inject(AccountService);
  const router = inject(Router);
  return accountService.identity().pipe(map(account => !account || peutImprimerRegion(accountService) || router.parseUrl('/accessdenied')));
};

/**
 * Le lien s'il mène à un écran permis, `null` sinon : `routerLink` laisse alors le texte sans lien,
 * plutôt que de conduire à « Accès refusé ».
 */
@Pipe({ name: 'lienPermis' })
export class LienPermisPipe implements PipeTransform {
  private readonly accountService = inject(AccountService);

  transform<T extends Lien>(lien: T | null | undefined): T | null {
    return lien && peutOuvrir(this.accountService, lien) ? lien : null;
  }
}
