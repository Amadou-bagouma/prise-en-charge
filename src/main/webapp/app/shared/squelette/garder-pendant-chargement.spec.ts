import { beforeEach, describe, expect, it } from 'vitest';
import { WritableSignal, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';

import { garderPendantChargement } from './garder-pendant-chargement';

describe('garderPendantChargement', () => {
  let affichees: WritableSignal<string[]>;
  let recues: WritableSignal<string[]>;
  let enChargement: WritableSignal<boolean>;

  beforeEach(() => {
    affichees = signal<string[]>([]);
    recues = signal(['visite précédente']);
    enChargement = signal(false);
    TestBed.runInInjectionContext(() => garderPendantChargement(affichees, recues, enChargement));
    TestBed.tick();
  });

  const charger = (lignes: string[]): void => {
    recues.set([]);
    enChargement.set(true);
    TestBed.tick();
    recues.set(lignes);
    enChargement.set(false);
    TestBed.tick();
  };

  it('ne montre pas ce qu’une visite précédente avait laissé', () => {
    expect(affichees()).toEqual([]);
  });

  it('garde les lignes en place jusqu’à l’arrivée des suivantes', () => {
    charger(['page 1']);
    recues.set([]);
    enChargement.set(true);
    TestBed.tick();
    expect(affichees()).toEqual(['page 1']);

    recues.set(['page 2']);
    enChargement.set(false);
    TestBed.tick();
    expect(affichees()).toEqual(['page 2']);
  });

  it('vide le tableau quand la recherche ne rend rien', () => {
    charger(['page 1']);
    charger([]);
    expect(affichees()).toEqual([]);
  });
});
