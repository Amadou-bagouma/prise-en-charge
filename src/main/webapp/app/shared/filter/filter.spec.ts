import { describe, expect, it } from 'vitest';
import { TestBed } from '@angular/core/testing';

import { FaIconLibrary } from '@fortawesome/angular-fontawesome';
import { faTimes } from '@fortawesome/free-solid-svg-icons';

import Filter from './filter';
import { FilterOption, FilterOptions } from './filter.model';

describe('Filtres posés', () => {
  it('les nomme en clair, une fois chacun, et les efface tous', () => {
    TestBed.inject(FaIconLibrary).addIcons(faTimes);
    const filtres = new FilterOptions([
      new FilterOption('regionId.equals', ['1']),
      new FilterOption('nom.contains', ['a']),
      new FilterOption('inconnu.in', ['x']),
    ]);
    const fixture = TestBed.createComponent(Filter);
    fixture.componentRef.setInput('filters', filtres);
    fixture.detectChanges();
    const page = fixture.nativeElement as HTMLElement;

    expect(page.textContent).toContain('Filtré par région, nom');
    expect(page.textContent).not.toContain('inconnu');
    page.querySelector<HTMLButtonElement>('[data-cy="effacerFiltres"]')!.click();
    expect(filtres.hasAnyFilterSet()).toBe(false);
  });
});
