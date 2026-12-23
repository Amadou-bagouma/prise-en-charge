import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';

import { map } from 'rxjs';

import { AccountService } from 'app/core/auth';
import { Action } from 'app/shared/jhipster/actions.constants';
import { Authority } from 'app/shared/jhipster/constants';

/**
 * Vrai pour qui tient le référentiel, ou contrôle des dossiers (vérification, validations).
 *
 * Les autres — l'agent, la saisie, le gestionnaire — ne lisent le référentiel que pour remplir
 * les listes de leurs formulaires (établissement, type de soin) : ils gardent ce droit de
 * lecture côté serveur, mais ni le menu, ni les écrans du référentiel ne leur sont ouverts.
 * Avoir une boîte de réception ne suffit plus : la saisie et le gestionnaire en ont une.
 */
export function voitReferentiel(accountService: AccountService): boolean {
  if (
    accountService.hasAnyAuthority([
      Authority.ADMIN,
      Action.REFERENTIEL_CREER,
      Action.REFERENTIEL_MODIFIER,
      Action.REFERENTIEL_SUPPRIMER,
      Action.ETABLISSEMENT_CREER,
      Action.DIRECTION_CREER,
    ])
  ) {
    return true;
  }
  return (
    accountService.hasAnyAuthority([Action.DEMANDE_VERIFIER, Action.DEMANDE_VALIDER_INFIRMERIE, Action.DEMANDE_VALIDER_DRH]) &&
    !accountService.hasAnyAuthority(Action.ESPACE_AGENT)
  );
}

/**
 * Ferme les écrans du référentiel à qui ne doit pas les voir, même en tapant l'adresse.
 *
 * Un visiteur non connecté passe : c'est `userRouteAccessService` qui le renvoie à la connexion.
 */
export const referentielVisibleGuard: CanActivateFn = () => {
  const accountService = inject(AccountService);
  const router = inject(Router);
  return accountService.identity().pipe(map(account => !account || voitReferentiel(accountService) || router.parseUrl('/accessdenied')));
};
