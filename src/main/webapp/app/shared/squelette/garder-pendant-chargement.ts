import { WritableSignal, effect } from '@angular/core';

/**
 * Remplit un tableau sans le vider entre deux pages.
 *
 * Pendant un chargement, la ressource n'a plus de valeur : la suivre à la lettre viderait le tableau à
 * chaque changement de page ou de filtre. Les lignes en place restent donc, estompées, jusqu'aux
 * suivantes.
 *
 * Seul compte ce que cet écran a lui-même chargé : la ressource est partagée, et garde sinon les lignes
 * de la visite précédente, peut-être celles d'un autre compte sur le même poste.
 */
export function garderPendantChargement<T>(cible: WritableSignal<T[]>, lignes: () => T[], enChargement: () => boolean): void {
  let chargementVu = false;
  effect(() => {
    const recues = lignes();
    if (enChargement()) {
      chargementVu = true;
    } else if (chargementVu) {
      cible.set(recues);
    }
  });
}
