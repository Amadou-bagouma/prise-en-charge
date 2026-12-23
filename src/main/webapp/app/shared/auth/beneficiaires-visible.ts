import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';

import { map } from 'rxjs';

import { AccountService } from 'app/core/auth';
import { Action } from 'app/shared/jhipster/actions.constants';
import { Authority } from 'app/shared/jhipster/constants';

/**
 * Les droits qui donnent accès au module Bénéficiaires : le tenir (agents, ayants droit, cartes),
 * le contrôler (vérification, validations), ou y avoir son propre dossier (espace agent).
 *
 * Lire les agents et les ayants droit n'en fait pas partie : le gestionnaire garde ce droit côté
 * serveur pour choisir l'assuré d'une demande, sans que le module lui soit ouvert.
 */
const DROITS_DU_MODULE: string[] = [
  Authority.ADMIN,
  Action.ESPACE_AGENT,
  Action.AGENT_CREER,
  Action.AGENT_MODIFIER,
  Action.AGENT_SUPPRIMER,
  Action.AGENT_CHANGER_STATUT,
  Action.AGENT_EXPORTER,
  Action.AYANT_DROIT_CREER,
  Action.AYANT_DROIT_MODIFIER,
  Action.AYANT_DROIT_SUPPRIMER,
  Action.AYANT_DROIT_CHANGER_STATUT,
  Action.AYANT_DROIT_EXPORTER,
  Action.AYANT_DROIT_VALIDER,
  Action.CARTE_CONSULTER,
  Action.CARTE_CREER,
  Action.CARTE_MODIFIER,
  Action.CARTE_SUPPRIMER,
  Action.CARTE_IMPRIMER,
  Action.CARTE_VALIDER_DRH_1,
  Action.CARTE_VALIDER_DRH_2,
  Action.DEMANDE_VERIFIER,
  Action.DEMANDE_VALIDER_INFIRMERIE,
  Action.DEMANDE_VALIDER_DRH,
];

/** Vrai pour qui a accès au module Bénéficiaires : menu, listes, fiches et fins de droit. */
export function voitBeneficiaires(accountService: AccountService): boolean {
  return accountService.hasAnyAuthority(DROITS_DU_MODULE);
}

/**
 * Ferme les écrans du module à qui ne doit pas les voir, même en tapant l'adresse.
 *
 * Un visiteur non connecté passe : c'est `userRouteAccessService` qui le renvoie à la connexion.
 */
export const beneficiairesVisibleGuard: CanActivateFn = () => {
  const accountService = inject(AccountService);
  const router = inject(Router);
  return accountService.identity().pipe(map(account => !account || voitBeneficiaires(accountService) || router.parseUrl('/accessdenied')));
};
