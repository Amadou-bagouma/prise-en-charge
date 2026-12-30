import { loadTranslations } from '@angular/localize';

// Bulles d'aide du calendrier : ng-bootstrap les fige au chargement de ses ecrans, donc avant bootstrap.
loadTranslations({
  'ngb.datepicker.previous-month': 'Mois précédent',
  'ngb.datepicker.next-month': 'Mois suivant',
  'ngb.datepicker.select-month': 'Choisir le mois',
  'ngb.datepicker.select-year': "Choisir l'année",
});

import('./bootstrap').catch((err: unknown) => console.error(err)); // NOSONAR
