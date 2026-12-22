import dayjs from 'dayjs/esm';

import { IDemandePriseEnCharge } from 'app/fonctionnalites/demande-prise-en-charge/demande-prise-en-charge.model';

export interface IPieceJustificative {
  id: number;
  nomFichier?: string | null;
  /** Référence de classement du dossier papier, si celui-ci existe encore. Facultative. */
  cheminFichier?: string | null;
  naturePiece?: string | null;
  /** Le fichier déposé, encodé. Absent des listes : seule la consultation d'une pièce le rapatrie. */
  contenu?: string | null;
  contenuContentType?: string | null;
  tailleFichier?: number | null;
  dateAjout?: dayjs.Dayjs | null;
  demande?: Pick<IDemandePriseEnCharge, 'id' | 'reference' | 'statut'> | null;
}

export type NewPieceJustificative = Omit<IPieceJustificative, 'id'> & { id: null };

/**
 * Une pièce ne se modifie ni ne se supprime que si son dossier est en saisie : au-delà, quelqu'un
 * se prononce dessus. Le serveur applique la même règle ; en joindre une nouvelle reste possible.
 */
export const pieceModifiable = (piece: Pick<IPieceJustificative, 'demande'>): boolean => piece.demande?.statut === 'EN_SAISIE';
