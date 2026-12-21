import { describe, expect, it } from 'vitest';

import { AccountService } from 'app/core/auth';
import { Action } from 'app/shared/jhipster/actions.constants';
import { Authority } from 'app/shared/jhipster/constants';

import { voitBeneficiaires } from './beneficiaires-visible';

/** Un compte réduit à ses droits : c'est tout ce que la règle regarde. */
function compte(...droits: string[]): AccountService {
  return {
    hasAnyAuthority: (attendus: string | string[]) => (Array.isArray(attendus) ? attendus : [attendus]).some(d => droits.includes(d)),
  } as AccountService;
}

describe('voitBeneficiaires', () => {
  it("le cache au gestionnaire, qui ne lit agents et ayants droit que pour choisir l'assuré d'une demande", () => {
    expect(voitBeneficiaires(compte(Authority.USER, Action.AGENT_CONSULTER, Action.AYANT_DROIT_CONSULTER, Action.DEMANDE_CREER))).toBe(
      false,
    );
  });

  it('le montre à qui tient les bénéficiaires ou les cartes', () => {
    expect(voitBeneficiaires(compte(Action.AGENT_CONSULTER, Action.AGENT_CREER))).toBe(true);
    expect(voitBeneficiaires(compte(Action.CARTE_CONSULTER))).toBe(true);
  });

  it('le montre à qui contrôle les dossiers, à l’agent pour son dossier, et à l’administrateur', () => {
    expect(voitBeneficiaires(compte(Action.AGENT_CONSULTER, Action.DEMANDE_VERIFIER))).toBe(true);
    expect(voitBeneficiaires(compte(Action.ESPACE_AGENT))).toBe(true);
    expect(voitBeneficiaires(compte(Authority.ADMIN))).toBe(true);
  });
});
