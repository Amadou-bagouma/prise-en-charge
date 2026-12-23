import { beforeEach, describe, expect, it } from 'vitest';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { Squelette } from './squelette';

describe('Squelette', () => {
  let fixture: ComponentFixture<Squelette>;
  const compter = (selecteur: string): number => (fixture.nativeElement as HTMLElement).querySelectorAll(selecteur).length;

  beforeEach(() => {
    fixture = TestBed.createComponent(Squelette);
  });

  it('prend la forme du tableau attendu et le dit aux lecteurs d’écran', () => {
    fixture.componentRef.setInput('lignes', 3);
    fixture.componentRef.setInput('colonnes', 5);
    fixture.detectChanges();

    expect(compter('.pec-squelette__rang')).toBe(3);
    expect(compter('.pec-squelette__trait')).toBe(15);
    expect((fixture.nativeElement as HTMLElement).querySelector('[role="status"]')?.textContent).toContain('Chargement');
  });

  it('se réduit à un seul trait pour un compteur', () => {
    fixture.componentRef.setInput('forme', 'nombre');
    fixture.detectChanges();

    expect(compter('.pec-squelette__trait')).toBe(1);
  });
});
