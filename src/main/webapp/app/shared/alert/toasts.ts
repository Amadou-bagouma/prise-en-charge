import { NgClass } from '@angular/common';
import { Component, computed, inject } from '@angular/core';

import { FontAwesomeModule } from '@fortawesome/angular-fontawesome';
import { IconProp } from '@fortawesome/fontawesome-svg-core';

import { AlertModel, AlertService, AlertType } from 'app/core/util';

import { AlertError } from './alert-error';

interface Toast {
  cle: string;
  type: AlertType;
  message: string;
  alertes: AlertModel[];
}

/** Ce que l'on voit de chaque type : jamais la couleur seule, toujours une icône et un mot. */
const PRESENTATION: Record<AlertType, { titre: string; icone: IconProp }> = {
  success: { titre: 'Opération réussie', icone: 'check' },
  info: { titre: 'Information', icone: 'info-circle' },
  warning: { titre: 'Attention', icone: 'triangle-exclamation' },
  danger: { titre: 'Opération impossible', icone: 'ban' },
};

const VISIBLES = 4;

/**
 * Les alertes de toute l'application, empilées en haut à droite.
 *
 * Posée une seule fois dans la coquille : une alerte survit ainsi au changement d'écran qui suit
 * souvent un enregistrement, et s'affiche par-dessus une fenêtre ouverte. Les erreurs du serveur
 * sont interprétées par {@link AlertError}, dont cette pile hérite.
 *
 * La barre qui se vide sert de minuterie : elle s'arrête quand on survole l'alerte ou qu'on y
 * place le focus, pour laisser le temps de lire.
 */
@Component({
  selector: 'jhi-toasts',
  templateUrl: './toasts.html',
  styleUrl: './toasts.scss',
  imports: [NgClass, FontAwesomeModule],
})
export class Toasts extends AlertError {
  readonly presentation = PRESENTATION;

  /** Le même message répété — un serveur injoignable en produit dix d'un coup — ne fait qu'une alerte. */
  readonly toasts = computed(() => {
    const parCle = new Map<string, Toast>();
    for (const alerte of [...this.generales.alerts(), ...this.alerts()]) {
      const message = alerte.message ?? '';
      const cle = `${alerte.type}:${message}`;
      const connu = parCle.get(cle);
      if (connu) {
        connu.alertes.push(alerte);
      } else {
        parCle.set(cle, { cle, type: alerte.type, message, alertes: [alerte] });
      }
    }
    return [...parCle.values()].slice(-VISIBLES);
  });

  private readonly generales = inject(AlertService);

  constructor() {
    super();
    // La barre fait office de minuterie : celle du service retirerait l'alerte pendant qu'on la lit.
    this.generales.timeout = 0;
  }

  fermer(toast: Toast): void {
    toast.alertes.forEach(alerte => alerte.close?.());
  }
}
