import { Component, input } from '@angular/core';

import { FontAwesomeModule } from '@fortawesome/angular-fontawesome';

import { IFilterOptions } from './filter.model';

/** Les critères tels qu'ils se disent. Les clés sont celles du serveur. */
const LIBELLES: Partial<Record<string, string>> = {
  nom: 'nom',
  libelle: 'libellé',
  titre: 'titre',
  reference: 'numéro de dossier',
  numeroCarte: 'numéro de carte',
  description: 'description',
  statut: 'statut',
  actif: 'situation',
  regionId: 'région',
  directionId: 'direction',
  gestionId: 'gestion',
  fonctionId: 'fonction',
  agentId: 'agent',
  etablissementSanteId: 'établissement',
};

@Component({
  selector: 'jhi-filter',
  imports: [FontAwesomeModule],
  templateUrl: './filter.html',
})
export default class Filter {
  readonly filters = input.required<IFilterOptions>();

  /** Le nom des critères posés ; leur valeur se lit déjà dans les champs de la liste. */
  criteres(): string[] {
    return [...new Set(this.filters().filterOptions.map(option => LIBELLES[option.name.split('.')[0]] ?? ''))].filter(Boolean);
  }

  clearAllFilters(): void {
    this.filters().clear();
  }

  clearFilter(filterName: string, value: string): void {
    this.filters().removeFilter(filterName, value);
  }
}
