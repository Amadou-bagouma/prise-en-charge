import dayjs from 'dayjs/esm';

import { IAgent } from 'app/fonctionnalites/agent/agent.model';
import { IAyantDroit } from 'app/fonctionnalites/ayant-droit/ayant-droit.model';
import { TypeBeneficiaire } from 'app/fonctionnalites/enumerations/type-beneficiaire.model';

export interface ICarteBeneficiaire {
  id: number;
  numeroCarte?: string | null;
  typeBeneficiaire?: keyof typeof TypeBeneficiaire | null;
  dateDebutValidite?: dayjs.Dayjs | null;
  dateFinValidite?: dayjs.Dayjs | null;
  dateEmission?: dayjs.Dayjs | null;
  statutValidation?: 'EN_ATTENTE_VALIDATION_DRH_1' | 'EN_ATTENTE_VALIDATION_DRH_2' | 'VALIDEE' | null;
  agent?: Pick<IAgent, 'id' | 'matricule'> | null;
  ayantDroit?: Pick<IAyantDroit, 'id' | 'nom'> | null;
}

/** Une carte avec tout ce qui s'imprime dessus : l'identité du titulaire et sa photo. */
export interface ICarteImprimable extends Pick<
  ICarteBeneficiaire,
  'id' | 'numeroCarte' | 'typeBeneficiaire' | 'dateDebutValidite' | 'dateFinValidite'
> {
  nom?: string | null;
  prenom?: string | null;
  fonction?: string | null;
  dateNaissance?: dayjs.Dayjs | null;
  telephone?: string | null;
  photo?: string | null;
  photoContentType?: string | null;
}

/** Ce que l'établissement des premières cartes d'une région va produire. */
export interface IPremieresCartes {
  agents: number;
  ayantsDroit: number;
  /** Parmi les cartes à établir, celles dont le titulaire n'a pas encore de photo. */
  sansPhoto: number;
  /** Agents et ayants droit laissés de côté, faute de dossier vérifié. */
  nonVerifies: number;
}

/** Un titulaire auquel la carte a été refusée, et pourquoi. */
export interface IRefusCarte {
  /** Le matricule de l'agent, y compris pour un ayant droit. */
  matricule: string;
  nom: string;
  prenom: string;
  motif: string;
}

/** Les cartes d'une région auxquelles le compte connecté peut donner un visa. */
export interface ICartesAViser {
  etape: 'EN_ATTENTE_VALIDATION_DRH_1' | 'EN_ATTENTE_VALIDATION_DRH_2';
  nombre: number;
  /** Parmi elles, celles dont le titulaire n'a pas de photo. */
  sansPhoto: number;
  /** La plus récente : le visa groupé ne va pas au-delà de ce qui a été annoncé. */
  derniere: number | null;
}

/** Le résultat d'un lot de cartes établies ou visées ; `suivant` est vide quand la région est terminée. */
export interface ILotCartes {
  traitees: number;
  refus: IRefusCarte[];
  suivant: number | null;
}

export type NewCarteBeneficiaire = Omit<ICarteBeneficiaire, 'id'> & { id: null };
