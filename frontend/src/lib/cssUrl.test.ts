import { describe, expect, it } from 'vitest';

import { cssUrl } from './cssUrl';

describe('cssUrl', () => {
  it('wraps a relative URL in a quoted url() value', () => {
    expect(cssUrl('api/images/0193a1b2')).toBe('url("api/images/0193a1b2")');
  });

  it('escapes quotes so the value cannot end the declaration', () => {
    expect(cssUrl('a") ; color: red; ("')).toBe('url("a\\") ; color: red; (\\"")');
  });
});
