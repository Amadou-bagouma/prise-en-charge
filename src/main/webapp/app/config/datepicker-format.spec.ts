import { afterEach, beforeEach, describe, expect, it, vitest } from 'vitest';

import { DateFrancaiseParserFormatter } from './datepicker-format';

describe('Format des calendriers', () => {
  const format = new DateFrancaiseParserFormatter();

  beforeEach(() => {
    vitest.useFakeTimers();
    vitest.setSystemTime(new Date(2026, 11, 30));
  });

  afterEach(() => vitest.useRealTimers());

  it('affiche jj-mm-aa', () => {
    expect(format.format({ year: 2026, month: 3, day: 5 })).toBe('05-03-26');
    expect(format.format({ year: 1980, month: 12, day: 31 })).toBe('31-12-80');
    expect(format.format({ year: 2000, month: 1, day: 1 })).toBe('01-01-00');
    expect(format.format(null)).toBe('');
  });

  it('comprend les saisies françaises et l’ancien format', () => {
    const attendue = { year: 2026, month: 3, day: 5 };
    for (const saisie of ['05-03-26', '5/3/26', '05.03.2026', ' 05-03-2026 ', '2026-03-05']) {
      expect(format.parse(saisie)).toEqual(attendue);
    }
  });

  it('refuse une saisie incomplète', () => {
    for (const saisie of ['', '05-03', '05-03-2', '05-03-202', 'demain']) {
      expect(format.parse(saisie)).toBeNull();
    }
  });

  it('garde quatre chiffres quand deux désigneraient un autre siècle', () => {
    expect(format.format({ year: 1930, month: 1, day: 1 })).toBe('01-01-1930');
    expect(format.format({ year: 1937, month: 1, day: 1 })).toBe('01-01-37');
    expect(format.format({ year: 2036, month: 1, day: 1 })).toBe('01-01-36');
  });

  it('relit toujours la date qu’il a affichée', () => {
    for (let year = 1900; year <= 2100; year++) {
      const date = { year, month: 2, day: 28 };
      expect(format.parse(format.format(date))).toEqual(date);
    }
  });
});
