import { Component, computed, inject, input } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';

import { FontAwesomeModule } from '@fortawesome/angular-fontawesome';

import { NatureReferentiel, RattachementsService } from './rattachements';
import { LienPermisPipe } from 'app/shared/auth';
import { Squelette } from 'app/shared/squelette';

/** Ce qui dépend d'un élément du référentiel, avec le chemin vers la liste déjà filtrée. */
@Component({
  selector: 'jhi-elements-rattaches',
  templateUrl: './elements-rattaches.html',
  imports: [LienPermisPipe, Squelette, FontAwesomeModule, RouterLink],
})
export class ElementsRattaches {
  readonly nature = input.required<NatureReferentiel>();
  readonly id = input.required<number>();
  readonly regionId = input<number | null>();

  private readonly rattachements = inject(RattachementsService);

  readonly liens = computed(() => this.rattachements.liens(this.nature(), this.id(), this.regionId()));
  readonly comptes = rxResource({ params: () => this.liens(), stream: ({ params }) => this.rattachements.compter(params) });

  filtre(critere: string, id: number): Record<string, number> {
    return { [`filter[${critere}.equals]`]: id };
  }
}
