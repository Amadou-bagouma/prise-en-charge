import { Component, computed, inject, input, output } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';

import { FontAwesomeModule } from '@fortawesome/angular-fontawesome';

import { AlertError } from 'app/shared/alert';
import { TranslateDirective } from 'app/shared/language';

import { NatureReferentiel, RattachementsService, effectif } from './rattachements';

/**
 * Le contenu d'une fenêtre de suppression du référentiel.
 *
 * Elle nomme ce qui va disparaître, et dit d'avance ce qui l'empêche : un élément encore utilisé est
 * de toute façon refusé par la base, après coup et sans explication.
 */
@Component({
  selector: 'jhi-suppression-referentiel',
  templateUrl: './suppression-referentiel.html',
  imports: [AlertError, FontAwesomeModule, TranslateDirective],
})
export class SuppressionReferentiel {
  /** Ce que l'on supprime, avec son article : « la région ». */
  readonly quoi = input.required<string>();
  readonly nom = input.required<string>();
  readonly id = input.required<number>();
  readonly nature = input<NatureReferentiel | null>(null);
  readonly regionId = input<number | null>();
  /** Ce qu'il vaut mieux faire à la place, s'il y a mieux. */
  readonly conseil = input('');

  readonly confirmer = output();
  readonly annuler = output();

  private readonly rattachements = inject(RattachementsService);

  readonly comptes = rxResource({
    params: () => ({ nature: this.nature(), id: this.id(), regionId: this.regionId() }),
    stream: ({ params }) =>
      this.rattachements.compter(params.nature ? this.rattachements.liens(params.nature, params.id, params.regionId) : []),
  });
  readonly utilises = computed(() => (this.comptes.value() ?? []).filter(element => element.nombre).map(effectif));
}
