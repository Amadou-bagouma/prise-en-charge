import { Component, computed, input } from '@angular/core';

import dayjs from 'dayjs/esm';

import { ICarteImprimable } from '../carte-beneficiaire.model';
import { MentionsCarte } from './mentions-carte.service';

/** Le recto et le verso d'une carte, à sa taille de fabrication. */
@Component({
  selector: 'jhi-carte-faces',
  templateUrl: './carte-faces.html',
  styleUrl: './carte-faces.scss',
})
export class CarteFaces {
  readonly carte = input.required<ICarteImprimable>();
  readonly mentions = input.required<MentionsCarte>();

  /** Au moins deux lignes trop longues pour tenir en grand : le recto passe en petites lettres. */
  readonly dense = computed(() => {
    const { nom, prenom, fonction } = this.carte();
    const longues = [(nom ?? '').length > 14, (prenom ?? '').length > 11, (fonction ?? '').length > 17];
    return longues.filter(Boolean).length > 1;
  });

  /** Une date telle qu'elle s'imprime sur la carte : 08/06/1986. */
  jour(date: dayjs.Dayjs | null | undefined): string {
    return date ? dayjs(date).format('DD/MM/YYYY') : '';
  }
}
