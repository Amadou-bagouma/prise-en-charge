import { describe, expect, it } from 'vitest';

import dayjs from 'dayjs/esm';

import { agentNomme, assurePourExport, echeance, nomAgent, nomBeneficiaire } from './lecture-demande';

describe('lecture d’une demande', () => {
  it.each([
    [-2, 'Dépassée de 2 j', 'danger'],
    [0, 'Aujourd’hui', 'danger'],
    [1, 'Demain', 'warn'],
    [3, 'Dans 3 j', 'warn'],
    [10, 'Dans 10 j', 'neutre'],
  ])('à %i jours, l’échéance se lit « %s »', (jours, libelle, ton) => {
    expect(echeance({ statut: 'EN_SAISIE', dateEcheance: dayjs().add(jours, 'day') })).toEqual({ libelle, ton });
  });

  it('n’alerte plus sur un dossier clos', () => {
    expect(echeance({ statut: 'VALIDEE', dateEcheance: dayjs().subtract(5, 'day') })).toBeNull();
  });

  it('nomme l’ayant droit quand le dossier est ouvert pour lui, l’agent sinon', () => {
    const agent = { id: 1, matricule: '3060', nom: 'SOULEY', prenom: 'Hadiza' };
    const ayantDroit = { id: 2, nom: 'SOULEY', prenom: 'Rahila' };

    expect(nomBeneficiaire({ typeBeneficiaire: 'AYANT_DROIT', agent, ayantDroit })).toBe('SOULEY Rahila');
    expect(nomBeneficiaire({ typeBeneficiaire: 'AGENT', agent })).toBe('SOULEY Hadiza');
    expect(nomBeneficiaire({ typeBeneficiaire: 'AGENT', agent: { id: 1, matricule: '3060' } })).toBe('3060');
  });

  it('sans le droit de voir les noms, garde le matricule et la qualité', () => {
    const demande = { typeBeneficiaire: 'AYANT_DROIT' as const, agent: { id: 1, matricule: '3060' }, ayantDroit: { id: 2 } };

    expect(nomBeneficiaire(demande)).toBe('Ayant droit');
    expect(nomAgent(demande)).toBe('3060');
    expect(agentNomme(demande)).toBe(false);
    expect(assurePourExport(demande)).toBe('Ayant droit (ayant droit de 3060)');
  });

  it('dit l’assuré sur une ligne pour les relevés', () => {
    const agent = { id: 1, matricule: '3061', nom: 'MAMANE', prenom: 'Ibrahim' };

    expect(assurePourExport({ typeBeneficiaire: 'AGENT', agent })).toBe('MAMANE Ibrahim (3061)');
    expect(assurePourExport({ typeBeneficiaire: 'AYANT_DROIT', agent, ayantDroit: { id: 2, nom: 'SOULEY', prenom: 'Rahila' } })).toBe(
      'SOULEY Rahila (ayant droit de MAMANE Ibrahim, 3061)',
    );
  });
});
