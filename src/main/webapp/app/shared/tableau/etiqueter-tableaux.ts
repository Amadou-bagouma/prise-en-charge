/**
 * Donne à chaque cellule des tableaux `pec-tbl` l'intitulé de sa colonne.
 *
 * Sur un téléphone, les lignes deviennent des fiches et l'en-tête disparaît (voir global.scss) :
 * l'intitulé s'affiche alors devant la valeur. Le faire ici, une fois, évite de le répéter à la
 * main dans une vingtaine d'écrans — et de l'oublier dans le suivant.
 */
export function etiqueterTableaux(racine: ParentNode): void {
  racine.querySelectorAll<HTMLTableElement>('table.pec-tbl').forEach(tableau => {
    const intitules = Array.from(tableau.tHead?.rows[0]?.cells ?? []).map(th =>
      th.querySelector('.visually-hidden') ? '' : th.textContent.trim(),
    );
    for (const corps of Array.from(tableau.tBodies)) {
      for (const ligne of Array.from(corps.rows)) {
        // Une cellule qui occupe toute la ligne (« Aucun agent ») ne relève d'aucune colonne.
        if (ligne.cells.length === intitules.length) {
          Array.from(ligne.cells).forEach((cellule, i) => {
            if (cellule.dataset['lib'] !== intitules[i]) {
              cellule.dataset['lib'] = intitules[i];
            }
          });
        }
      }
    }
  });
}

/** Suit les tableaux à mesure qu'ils se remplissent, au plus une fois par image affichée. */
export function activerEtiquettesDesTableaux(): void {
  if (typeof document === 'undefined') {
    return;
  }
  let prevu = false;
  const planifier = (): void => {
    if (prevu) {
      return;
    }
    prevu = true;
    requestAnimationFrame(() => {
      prevu = false;
      etiqueterTableaux(document);
    });
  };
  planifier();
  new MutationObserver(planifier).observe(document.body, { childList: true, subtree: true, characterData: true });
}
