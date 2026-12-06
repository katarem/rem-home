import { describe, expect, it } from 'vitest';

import { needsCsrfToken, readCsrfToken } from './csrf';

describe('readCsrfToken', () => {
  it('reads the XSRF-TOKEN cookie among others', () => {
    expect(readCsrfToken('theme=dark; XSRF-TOKEN=abc-123; lang=es')).toBe('abc-123');
  });

  it('decodes the cookie value', () => {
    expect(readCsrfToken('XSRF-TOKEN=a%2Bb%3D')).toBe('a+b=');
  });

  it('returns null when the server has not issued a token yet', () => {
    expect(readCsrfToken('theme=dark')).toBeNull();
    expect(readCsrfToken('')).toBeNull();
  });

  it('does not match cookies whose name only contains the token name', () => {
    expect(readCsrfToken('OLD-XSRF-TOKEN=stale')).toBeNull();
  });
});

describe('needsCsrfToken', () => {
  it('is required for state-changing methods only', () => {
    expect(['POST', 'PUT', 'DELETE', 'PATCH'].every(needsCsrfToken)).toBe(true);
    expect(['GET', 'HEAD', 'OPTIONS', 'get'].some(needsCsrfToken)).toBe(false);
  });
});
