import dayjs from 'dayjs/esm';

import { IDemandePriseEnCharge } from './demande-prise-en-charge.model';

/** Un dossier clos n'attend plus personne : son échéance n'a plus à alerter. */
const STATUTS_CLOS = ['VALIDEE', 'REJETEE', 'EXPIREE', 'ANNULEE', 'CLOTUREE'];

/** En deçà, il reste trop peu de temps pour que le dossier attende. */
const JOURS_PROCHES = 3;

type Demande = Pick<IDemandePriseEnCharge, 'statut' | 'dateEcheance' | 'typeBeneficiaire' | 'agent' | 'ayantDroit'>;

/** L'échéance telle qu'elle se dit, avec le ton qui convient ; rien pour un dossier clos ou sans terme. */
export function echeance(demande: Demande): { libelle: string; ton: 'danger' | 'warn' | 'neutre' } | null {
  if (!demande.dateEcheance || STATUTS_CLOS.includes(demande.statut ?? '')) {
    return null;
  }
  const jours = demande.dateEcheance.startOf('day').diff(dayjs().startOf('day'), 'day');
  if (jours < 0) {
    return { libelle: `Dépassée de ${-jours} j`, ton: 'danger' };
  }
  if (jours === 0) {
    return { libelle: 'Aujourd’hui', ton: 'danger' };
  }
  return { libelle: jours === 1 ? 'Demain' : `Dans ${jours} j`, ton: jours <= JOURS_PROCHES ? 'warn' : 'neutre' };
}

const nomComplet = (personne?: { nom?: string | null; prenom?: string | null } | null): string =>
  [personne?.nom, personne?.prenom].filter(Boolean).join(' ');

/**
 * Pour qui le dossier est ouvert.
 *
 * Le serveur ne rend les noms qu'à qui a le droit de consulter les personnes : sans eux, l'agent se
 * désigne par son matricule, et l'ayant droit par sa seule qualité.
 */
export function nomBeneficiaire(demande: Demande): string {
  if (demande.typeBeneficiaire !== 'AYANT_DROIT') {
    return nomAgent(demande) || 'Bénéficiaire non renseigné';
  }
  return nomComplet(demande.ayantDroit) || (demande.ayantDroit?.id ? 'Ayant droit' : 'Bénéficiaire non renseigné');
}

export function nomAgent(demande: Demande): string {
  return nomComplet(demande.agent) || (demande.agent?.matricule ?? '');
}

/** Vrai si le nom de l'agent est connu : son matricule n'est alors plus déjà affiché à sa place. */
export function agentNomme(demande: Demande): boolean {
  return nomComplet(demande.agent) !== '';
}

/** L'assuré sur une seule ligne, pour un relevé : « SOULEY Rahila (ayant droit de MAMANE Ibrahim, 3061) ». */
export function assurePourExport(demande: Demande): string {
  const matricule = agentNomme(demande) ? demande.agent?.matricule : null;
  const precisions = [demande.typeBeneficiaire === 'AYANT_DROIT' ? `ayant droit de ${nomAgent(demande)}` : null, matricule].filter(Boolean);
  return nomBeneficiaire(demande) + (precisions.length ? ` (${precisions.join(', ')})` : '');
}
