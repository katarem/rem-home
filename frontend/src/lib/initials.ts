/**
 * Up to two letters for an avatar: the first character of the first and last word of the name ("Ada
 * Lovelace" → "AL", "Alice" → "A"), or an empty string when the name has no words.
 */
export function initialsOf(displayName: string): string {
  const words = displayName
    .trim()
    .split(/\s+/)
    .filter((word) => word !== '');
  const first = words.at(0);
  if (first === undefined) {
    return '';
  }
  const last = words.length > 1 ? words.at(-1) : undefined;
  return [first, last]
    .filter((word) => word !== undefined)
    .map((word) => firstCharacter(word).toLocaleUpperCase())
    .join('');
}

/** By code point, so a letter outside the Basic Multilingual Plane is not split in half. */
function firstCharacter(word: string): string {
  return Array.from(word)[0] ?? '';
}
