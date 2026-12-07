import { describe, expect, it } from 'vitest';

import { initialsOf } from './initials';

describe('initialsOf', () => {
  it.each([
    ['Alice', 'A'],
    ['Ada Lovelace', 'AL'],
    ['  maría  josé  garcía ', 'MG'],
    ['émile', 'É'],
    ['𝒜da', '𝒜'],
    ['', ''],
    ['   ', ''],
  ])('turns "%s" into "%s"', (displayName, expected) => {
    expect(initialsOf(displayName)).toBe(expected);
  });
});
