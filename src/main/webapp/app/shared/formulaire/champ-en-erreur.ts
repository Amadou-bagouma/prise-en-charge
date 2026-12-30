/**
 * Ramène l'utilisateur au premier champ à corriger, dans l'ordre de l'écran.
 *
 * Un sélecteur est doublé par son champ de recherche (voir select-search) : c'est ce champ,
 * le seul visible, qui reçoit alors le focus. Un champ date et heure le passe à sa date.
 */
export function focaliserPremierChampEnErreur(racine: HTMLElement): void {
  const champ = racine.querySelector<HTMLElement>('[formControlName].ng-invalid');
  if (!champ) {
    return;
  }
  const recherche = champ.id ? racine.querySelector<HTMLElement>(`#${CSS.escape(champ.id)}-recherche`) : null;
  (recherche ?? (champ.matches('jhi-champ-date-heure') ? champ.querySelector<HTMLElement>('input') : null) ?? champ).focus();
}
