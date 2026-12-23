import { describe, expect, it } from 'vitest';
import { readFileSync } from 'node:fs';
import { Route } from '@angular/router';

import rubriques from 'app/fonctionnalites/fonctionnalite.routes';
import { DROITS_DE_LECTURE } from './ecrans';

/** Le contrôleur qui répond aux écrans de chaque rubrique. */
const CONTROLEURS: Record<string, string> = {
  agent: 'Agent',
  'ayant-droit': 'AyantDroit',
  'carte-beneficiaire': 'CarteBeneficiaire',
  'demande-prise-en-charge': 'DemandePriseEnCharge',
  'piece-justificative': 'PieceJustificative',
  'historique-action': 'HistoriqueAction',
  notification: 'Notification',
  tache: 'Tache',
  'etablissement-sante': 'EtablissementSante',
  'type-soin': 'TypeSoin',
  direction: 'Direction',
  gestion: 'Gestion',
  fonction: 'Fonction',
  region: 'Region',
  profil: 'Profil',
};

/** Les droits du `@PreAuthorize` qui suit l'annotation donnée, dans le code du contrôleur ; `null` sans ce point d'entrée. */
function droitsDuServeur(controleur: string, annotation: string): string[] | null {
  const source = readFileSync(`src/main/java/com/mycompany/myapp/web/rest/${controleur}Resource.java`, 'utf8');
  const debut = source.indexOf(`    ${annotation}`);
  if (debut < 0) {
    return null;
  }
  const entete = source.slice(debut, source.indexOf('    public ', debut));
  return [...entete.matchAll(/(?:ActionsConstants|AuthoritiesConstants)\.(\w+)/g)].map(m => `ROLE_${m[1]}`).sort();
}

const ECRANS = [
  { chemin: '', annotation: '@GetMapping("")' },
  { chemin: ':id/view', annotation: '@GetMapping("/{id}")' },
  { chemin: 'new', annotation: '@PostMapping("")' },
  { chemin: ':id/edit', annotation: '@PutMapping("/{id}")' },
];

/** Un droit changé d'un seul côté fait échouer ce test : l'écran et le serveur doivent dire la même chose. */
describe('Les droits du front sont ceux du serveur', () => {
  it('couvre chaque rubrique de la table', () => {
    expect(Object.keys(CONTROLEURS).sort()).toEqual(Object.keys(DROITS_DE_LECTURE).sort());
  });

  it.each(Object.entries(CONTROLEURS))('%s', async (rubrique, controleur) => {
    const route = rubriques.find(r => r.path === rubrique);
    const { default: ecrans } = (await route!.loadChildren!()) as { default: Route[] };

    expect([...DROITS_DE_LECTURE[rubrique]].sort()).toEqual(droitsDuServeur(controleur, '@GetMapping("")'));

    for (const { chemin, annotation } of ECRANS) {
      const ecran = ecrans.find(e => e.path === chemin);
      if (ecran) {
        const exiges = [...(ecran.data?.authorities ?? []), ...(ecran.data?.authoriteRequise ? [ecran.data.authoriteRequise] : [])].sort();
        expect(exiges, `/${rubrique}/${chemin}`).toEqual(droitsDuServeur(controleur, annotation));
      }
    }
  });
});
