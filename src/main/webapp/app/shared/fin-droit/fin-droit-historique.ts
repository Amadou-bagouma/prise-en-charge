import { NgClass } from '@angular/common';
import { Component, input, output } from '@angular/core';

import { FontAwesomeModule } from '@fortawesome/angular-fontawesome';

import { FormatMediumDatePipe, FormatMediumDatetimePipe } from 'app/shared/date';

import { IFinDroit, libelleEtatFinDroit, nomConcerne, tonEtatFinDroit } from './fin-droit.model';

/**
 * L'historique des fins de droit d'un agent (et de ses ayants droit) ou d'un ayant droit :
 * cause, date d'effet, acte, qui l'a décidée et quand, et ce qu'elle est devenue.
 */
@Component({
  selector: 'jhi-fin-droit-historique',
  templateUrl: './fin-droit-historique.html',
  imports: [NgClass, FontAwesomeModule, FormatMediumDatePipe, FormatMediumDatetimePipe],
})
export class FinDroitHistorique {
  readonly finsDroit = input<IFinDroit[]>([]);

  /** Affiche la colonne « Concerne » : utile sur la fiche d'un agent, où figurent aussi ses ayants droit. */
  readonly avecBeneficiaire = input(false);

  readonly peutAnnuler = input(false);

  /** Le droit sur les lignes d'ayants droit, quand la fiche les mêle à celles de l'agent. */
  readonly peutAnnulerAyantsDroit = input<boolean | null>(null);

  readonly annuler = output<IFinDroit>();

  libelleEtat = libelleEtatFinDroit;
  tonEtat = tonEtatFinDroit;

  concerne = nomConcerne;

  /** Seule une décision programmée s'annule, et par qui a le droit d'en prendre une pour cette personne. */
  annulable(f: IFinDroit): boolean {
    return f.etat === 'PROGRAMMEE' && (f.ayantDroitId ? (this.peutAnnulerAyantsDroit() ?? this.peutAnnuler()) : this.peutAnnuler());
  }
}
