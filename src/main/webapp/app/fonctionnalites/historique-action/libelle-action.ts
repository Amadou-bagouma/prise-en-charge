/** Les gestes que le circuit inscrit au journal, tels qu'on les nomme à l'écran. */
const LIBELLES: Record<string, string> = {
  CREATION: 'Demande créée',
  SOUMISSION: 'Demande soumise',
  RESOUMISSION: 'Demande soumise à nouveau',
  VERIFICATION_RH: 'Vérifiée par les ressources humaines',
  VALIDATION_INFIRMERIE: 'Validée par l’infirmerie',
  VALIDATION_DRH: 'Validée par la DRH',
  RETOUR: 'Retournée à l’auteur',
  REJET: 'Rejetée',
  ANNULATION: 'Annulée',
  EXPIRATION: 'Délai de validité dépassé',
  CHANGEMENT_STATUT: 'Situation modifiée',
  VALIDATION_AGENT: 'Dossier de l’agent validé',
  VALIDATION_RATTACHEMENT: 'Rattachement vérifié',
  VALIDATION_CARTE_DRH_1: 'Premier visa DRH donné',
  VALIDATION_CARTE_DRH_2: 'Second visa DRH donné',
  DUPLICATA_CARTE: 'Duplicata de carte établi',
  DETACHEMENT_CNSS: 'Détachement à la CNSS modifié',
  FIN_DROIT_DECIDEE: 'Fin de droit décidée',
  FIN_DROIT_APPLIQUEE: 'Fin de droit appliquée',
  FIN_DROIT_ANNULEE: 'Fin de droit annulée',
};

/** « VALIDATION_DRH » se lit « Validée par la DRH » ; un code inconnu reste au moins lisible. */
export function libelleAction(action: string | null | undefined): string {
  if (!action) {
    return '—';
  }
  if (action in LIBELLES) {
    return LIBELLES[action];
  }
  // Un texte déjà rédigé se rend tel quel ; seul un code en capitales est remis en forme.
  return /^[A-Z0-9_]+$/.test(action) ? action.charAt(0) + action.slice(1).toLowerCase().replaceAll('_', ' ') : action;
}
