import dayjs from 'dayjs/esm';

export type EtatFinDroit = 'PROGRAMMEE' | 'APPLIQUEE' | 'ANNULEE' | 'LEVEE';

export interface IFinDroit {
  id: number | null;
  type: string;
  libelleType: string;
  etat: EtatFinDroit | null;
  dateEffet: dayjs.Dayjs | null;
  reference?: string | null;
  observation?: string | null;
  agentId?: number | null;
  agentMatricule?: string | null;
  agentNom?: string | null;
  agentPrenom?: string | null;
  ayantDroitId?: number | null;
  ayantDroitNom?: string | null;
  ayantDroitPrenom?: string | null;
  ayantDroitLien?: string | null;
  creePar?: string | null;
  creeLe?: dayjs.Dayjs | null;
  appliqueLe?: dayjs.Dayjs | null;
  clotureLe?: dayjs.Dayjs | null;
  cloturePar?: string | null;
  motifCloture?: string | null;
  /** La décision qui a réintégré l'agent, quand la fin de droit est levée. */
  decisionReintegration?: string | null;
}

/** Une cause de fin de droit proposée au choix, avec ce qu'elle entraîne. */
export interface TypeFinDroit {
  valeur: string;
  libelle: string;
  consequence: string;
  /** Vrai si le droit est seulement suspendu, jusqu'à une réintégration. */
  temporaire?: boolean;
}

/** Ne s'applique pas à un agent détaché à la CNSS : il part à la retraite dans son organisme d'origine. */
export const DEPART_RETRAITE = 'DEPART_RETRAITE';

/**
 * Les causes de fin de droit d'un agent. Les valeurs reprennent celles de `TypeFinDroit` côté
 * serveur, qui refuse une cause inconnue ou qui ne s'applique pas à un agent.
 */
export const TYPES_FIN_DROIT_AGENT: TypeFinDroit[] = [
  {
    valeur: DEPART_RETRAITE,
    libelle: 'Départ à la retraite',
    consequence: 'Situation « Retraité ». Ses ayants droit perdent aussi le droit.',
  },
  { valeur: 'LICENCIEMENT', libelle: 'Licenciement', consequence: 'Radié des effectifs, ainsi que ses ayants droit.' },
  { valeur: 'REVOCATION', libelle: 'Révocation', consequence: 'Radié des effectifs, ainsi que ses ayants droit.' },
  { valeur: 'DEMISSION', libelle: 'Démission', consequence: 'Radié des effectifs, ainsi que ses ayants droit.' },
  { valeur: 'FIN_CONTRAT', libelle: 'Fin de contrat', consequence: 'Radié des effectifs, ainsi que ses ayants droit.' },
  {
    valeur: 'DISPONIBILITE',
    libelle: 'Disponibilité',
    consequence: 'Droits suspendus, pour lui et ses ayants droit, jusqu’à sa réintégration. Les cartes restent valables.',
    temporaire: true,
  },
  {
    valeur: 'DETACHEMENT',
    libelle: 'Détachement',
    consequence: 'Droits suspendus, pour lui et ses ayants droit, jusqu’à sa réintégration. Les cartes restent valables.',
    temporaire: true,
  },
  { valeur: 'DECES', libelle: 'Décès', consequence: 'Situation « Décédé ». Ses ayants droit perdent le droit ouvert par lui.' },
  { valeur: 'AUTRE', libelle: 'Autre cause', consequence: 'Radié des effectifs. Précisez la cause dans l’observation.' },
];

export const TYPES_FIN_DROIT_AYANT_DROIT: TypeFinDroit[] = [
  { valeur: 'LIMITE_AGE', libelle: 'Limite d’âge atteinte', consequence: 'Radié. Posée automatiquement le jour de l’anniversaire.' },
  { valeur: 'DIVORCE', libelle: 'Divorce', consequence: 'Le conjoint est radié.' },
  { valeur: 'MARIAGE', libelle: 'Mariage de l’enfant', consequence: 'L’enfant est radié.' },
  { valeur: 'DECES', libelle: 'Décès', consequence: 'Situation « Décédé ».' },
  { valeur: 'AUTRE', libelle: 'Autre cause', consequence: 'Radié. Précisez la cause dans l’observation.' },
];

/** Nombre de jours d'ici la date d'effet : négatif si elle est passée, `null` si elle est inconnue. */
export function joursAvantEffet(finDroit: IFinDroit): number | null {
  return finDroit.dateEffet?.startOf('day').diff(dayjs().startOf('day'), 'day') ?? null;
}

/** « Aujourd'hui », « Demain », « Dans 12 jours » : l'échéance telle qu'on la dit. */
export function libelleEcheance(finDroit: IFinDroit): string {
  const jours = joursAvantEffet(finDroit);
  if (jours === null) {
    return 'Date inconnue';
  }
  if (jours < 0) {
    return 'Échue';
  }
  return jours === 0 ? 'Aujourd’hui' : jours === 1 ? 'Demain' : `Dans ${jours} jours`;
}

/** Nom de la personne qui perd son droit : l'ayant droit s'il s'agit de lui, l'agent sinon. */
export function nomConcerne(finDroit: IFinDroit): string {
  const [nom, prenom] = finDroit.ayantDroitId
    ? [finDroit.ayantDroitNom, finDroit.ayantDroitPrenom]
    : [finDroit.agentNom, finDroit.agentPrenom];
  return [nom, prenom].filter(Boolean).join(' ') || '—';
}

export function libelleEtatFinDroit(etat: EtatFinDroit | null | undefined): string {
  switch (etat) {
    case 'PROGRAMMEE':
      return 'Programmée';
    case 'APPLIQUEE':
      return 'Appliquée';
    case 'ANNULEE':
      return 'Annulée';
    case 'LEVEE':
      return 'Levée (réintégration)';
    default:
      return 'Prévue';
  }
}

export function tonEtatFinDroit(etat: EtatFinDroit | null | undefined): string {
  switch (etat) {
    case 'APPLIQUEE':
      return 'danger';
    case 'PROGRAMMEE':
      return 'warn';
    case 'LEVEE':
      return 'ok';
    default:
      return 'neutre';
  }
}
