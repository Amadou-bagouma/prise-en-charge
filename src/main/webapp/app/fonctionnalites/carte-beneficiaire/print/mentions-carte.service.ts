import { Service, inject } from '@angular/core';

import { Observable, catchError, map, of, switchMap } from 'rxjs';

import { IParametre } from 'app/fonctionnalites/parametre/parametre.model';
import { ParametreService } from 'app/fonctionnalites/parametre/service/parametre.service';

/** Ce qui s'imprime à l'identique au verso de toutes les cartes. */
export interface MentionsCarte {
  /** Les numéros à appeler, pour qui trouve une carte perdue. */
  telephoneDirection: string;
  telephoneInfirmerie: string;
  /** Le nom du directeur général, imprimé sous sa signature : une signature seule ne se lit pas. */
  nomDirecteur: string;
  /** L'image de la signature, ou `null` si aucune n'a été déposée au référentiel. */
  signature: string | null;
}

export const MENTIONS_VIDES: MentionsCarte = { telephoneDirection: '', telephoneInfirmerie: '', nomDirecteur: '', signature: null };

@Service()
export class MentionsCarteService {
  private readonly parametreService = inject(ParametreService);

  /**
   * Va chercher au référentiel le nom du directeur général, sa signature et les téléphones.
   *
   * Une carte sans signature s'imprime quand même : bloquer l'impression parce qu'une image
   * manque au référentiel laisserait l'agent sans carte pour une raison qui ne le regarde pas.
   * L'emplacement reste vide, et cela se voit.
   */
  charger(): Observable<MentionsCarte> {
    return this.parametreService.query().pipe(
      switchMap(parametres => {
        const valeur = (code: string): string => parametres.find((p: IParametre) => p.code === code)?.valeur ?? '';
        const mentions: MentionsCarte = {
          telephoneDirection: valeur('TELEPHONE_DIRECTION_GENERALE'),
          telephoneInfirmerie: valeur('TELEPHONE_INFIRMERIE'),
          nomDirecteur: valeur('NOM_DIRECTEUR_GENERAL'),
          signature: null,
        };
        const image = parametres.find((p: IParametre) => p.code === 'SIGNATURE_DIRECTEUR_GENERAL');
        if (!image?.valeurBinaireContentType || !image.code) {
          return of(mentions);
        }
        // Chargée avec le jeton de connexion : une balise `<img>` seule serait refusée.
        return this.parametreService.imageEnDonnees(image.code).pipe(
          map(signature => ({ ...mentions, signature: signature || null })),
          catchError(() => of(mentions)),
        );
      }),
      catchError(() => of(MENTIONS_VIDES)),
    );
  }
}
