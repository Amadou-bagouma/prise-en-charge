import { IRegion } from 'app/fonctionnalites/region/region.model';

export interface IEtablissementSante {
  id: number;
  code?: string | null;
  nom?: string | null;
  adresse?: string | null;
  telephone?: string | null;
  actif?: boolean | null;
  /** Seuls les comptes de cette région voient et gèrent l'établissement. */
  region?: Pick<IRegion, 'id' | 'nom'> | null;
}

export type NewEtablissementSante = Omit<IEtablissementSante, 'id'> & { id: null };
