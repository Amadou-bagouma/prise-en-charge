import { FormControl } from '@angular/forms';

import { LienParente } from 'app/fonctionnalites/enumerations/lien-parente.model';

/**
 * Pour un enfant, le champ Nom recoit le nom puis le prenom de l'agent (« ABDOU MOHAMED ») :
 * des qu'on choisit « Enfant », il ne reste qu'a saisir le prenom de l'enfant.
 *
 * Ne remplace jamais un nom tape a la main : le champ n'est rempli que s'il est vide ou s'il
 * contient encore le nom pose automatiquement. Si on quitte « Enfant », ce nom automatique est
 * retire.
 *
 * @param nomPrerempli le nom pose automatiquement au coup precedent, null s'il n'y en a pas
 * @returns le nom pose automatiquement apres ce coup, a repasser au prochain appel
 */
export function preremplirNomEnfant(
  nom: FormControl<string | null | undefined>,
  lien: keyof typeof LienParente | null | undefined,
  agent: { nom?: string | null; prenom?: string | null } | null | undefined,
  nomPrerempli: string | null,
): string | null {
  const actuel = nom.value?.trim() ?? '';
  const modifiable = actuel === '' || actuel === nomPrerempli;
  if (!modifiable) {
    return null;
  }
  const nomPropre = nomCompletAgent(agent);
  if (lien === 'ENFANT' && nomPropre) {
    nom.setValue(nomPropre);
    return nomPropre;
  }
  if (nomPrerempli !== null) {
    nom.setValue(null);
  }
  return null;
}

/**
 * « NOM PRENOM » de l'agent. Certains noms d'agents ont des espaces en trop : on les retire,
 * pour comparer et pour afficher.
 */
export function nomCompletAgent(agent: { nom?: string | null; prenom?: string | null } | null | undefined): string {
  return [agent?.nom, agent?.prenom]
    .map(partie => partie?.trim().replace(/\s+/g, ' ') ?? '')
    .filter(partie => partie !== '')
    .join(' ');
}
