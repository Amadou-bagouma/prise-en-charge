import { StatutValidationAgent } from './agent.model';

/** Libelle le circuit de verification du dossier d'un agent. */
export function libelleValidationAgent(statut?: StatutValidationAgent | null): string {
  return statut === 'VALIDE' ? 'Dossier validé' : 'Dossier à valider';
}

/** Le texte reste visible à côté du ton : la couleur ne porte jamais seule le sens. */
export function tonValidationAgent(statut?: StatutValidationAgent | null): string {
  return statut === 'VALIDE' ? 'ok' : 'warn';
}

export function enSaisieAgent(statut?: StatutValidationAgent | null): boolean {
  return statut !== 'VALIDE';
}
