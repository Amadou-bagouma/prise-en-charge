import { Component, input } from '@angular/core';

import { IRefusCarte } from './carte-beneficiaire.model';

/** Les titulaires écartés d'une opération groupée sur les cartes, et pourquoi. */
@Component({
  selector: 'jhi-refus-cartes',
  template: `
    <section class="pec-panneau">
      <div class="pec-panneau__tete">
        <span class="pec-panneau__titre">Cartes refusées</span>
        <span class="pec-muted">{{ refus().length }}</span>
      </div>
      <div class="pec-tbl-zone">
        <table class="pec-tbl" aria-label="Cartes refusées" data-cy="refusCartes">
          <thead>
            <tr>
              <th scope="col">Matricule de l'agent</th>
              <th scope="col">Titulaire</th>
              <th scope="col">Motif</th>
            </tr>
          </thead>
          <tbody>
            @for (ligne of refus(); track $index) {
              <tr>
                <td>{{ ligne.matricule }}</td>
                <td>{{ ligne.nom }} {{ ligne.prenom }}</td>
                <td>{{ ligne.motif }}</td>
              </tr>
            }
          </tbody>
        </table>
      </div>
    </section>
  `,
})
export class RefusCartes {
  readonly refus = input.required<IRefusCarte[]>();
}
