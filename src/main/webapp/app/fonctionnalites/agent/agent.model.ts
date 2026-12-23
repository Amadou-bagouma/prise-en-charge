import dayjs from 'dayjs/esm';

import { IDirection } from 'app/fonctionnalites/direction/direction.model';
import { IFonction } from 'app/fonctionnalites/fonction/fonction.model';
import { IGestion } from 'app/fonctionnalites/gestion/gestion.model';
import { GroupeAgent } from 'app/fonctionnalites/enumerations/groupe-agent.model';
import { Sexe } from 'app/fonctionnalites/enumerations/sexe.model';

/** Situation d'un agent au regard de la couverture médicale. */
export type StatutAgent = 'ACTIF' | 'SUSPENDU' | 'RETRAITE' | 'RADIE' | 'DECEDE';

/** Avancement du dossier de l'agent dans le circuit de verification RH. */
export type StatutValidationAgent = 'EN_SAISIE' | 'VALIDE';

export interface IAgent {
  id: number;
  matricule?: string | null;
  /** Toujours renseignée : un dossier sans situation connue laisserait le guichet décider au cas par cas. */
  statut?: StatutAgent | null;
  statutValidation?: StatutValidationAgent | null;
  dateValidation?: dayjs.Dayjs | null;
  /** Né un 1er janvier : vrai pour « né vers », faux pour une date exacte, absent si ce n'est pas précisé. */
  neVers?: boolean | null;
  /**
   * Agent d'un autre organisme venu servir à la CNSS : la fin de droit pour retraite ne s'applique pas.
   * À ne pas confondre avec la fin de droit « Détachement », qui vise un agent de la CNSS parti ailleurs.
   */
  detache?: boolean | null;
  organismeOrigine?: string | null;
  dateStatut?: dayjs.Dayjs | null;
  motifStatut?: string | null;
  nom?: string | null;
  prenom?: string | null;
  dateNaissance?: dayjs.Dayjs | null;
  lieuNaissance?: string | null;
  sexe?: keyof typeof Sexe | null;
  groupe?: keyof typeof GroupeAgent | null;
  dateEmbauche?: dayjs.Dayjs | null;
  telephone?: string | null;
  personneAContacter?: string | null;
  groupeSanguin?: string | null;
  fonction?: Pick<IFonction, 'id' | 'libelle'> | null;
  photo?: string | null;
  photoContentType?: string | null;
  direction?: Pick<IDirection, 'id' | 'nom'> | null;
  gestion?: Pick<IGestion, 'id' | 'nom'> | null;
}

/** Une date au 1er janvier cache souvent une année seule connue : il faut dire si la personne est « née vers ». */
export function neUnPremierJanvier(date: dayjs.Dayjs | null | undefined): boolean {
  return dayjs.isDayjs(date) && date.isValid() && date.month() === 0 && date.date() === 1;
}

export type NewAgent = Omit<IAgent, 'id'> & { id: null };
