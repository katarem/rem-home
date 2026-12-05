import { describe, expect, it } from 'vitest';

import type { AdminApp } from './adminAppTypes';
import { appFormSchema, toAppFormValues, type AppFormValues } from './appFormSchema';

function formValues(overrides: Partial<AppFormValues> = {}): AppFormValues {
  return {
    ...toAppFormValues(),
    name: 'Jellyfin',
    url: 'https://jellyfin.example.com',
    ...overrides,
  };
}

function issueMessages(values: AppFormValues): Record<string, string | undefined> {
  const result = appFormSchema.safeParse(values);
  if (result.success) {
    return {};
  }
  return Object.fromEntries(
    result.error.issues.map((issue) => [issue.path.join('.'), issue.message]),
  );
}

describe('appFormSchema', () => {
  it('turns the form values into an AppRequest with defaults for a new app', () => {
    expect(appFormSchema.parse(formValues())).toEqual({
      name: 'Jellyfin',
      url: 'https://jellyfin.example.com',
      description: '',
      requiredGroups: [],
      sortOrder: 0,
      openInNewTab: false,
      iconMode: 'AUTO',
      iconRef: null,
    });
  });

  it('splits required groups on commas and whitespace, keeping case and removing duplicates', () => {
    const request = appFormSchema.parse(
      formValues({ requiredGroups: ' jellyfin_user, Ops  ops,,jellyfin_user\nmedia ' }),
    );

    expect(request.requiredGroups).toEqual(['jellyfin_user', 'Ops', 'ops', 'media']);
  });

  it('trims text fields and parses the sort order', () => {
    const request = appFormSchema.parse(
      formValues({ name: '  Jellyfin ', description: ' Movies ', sortOrder: ' -5 ' }),
    );

    expect(request).toMatchObject({ name: 'Jellyfin', description: 'Movies', sortOrder: -5 });
  });

  it.each([
    [{ name: '   ' }, 'name', 'nameRequired'],
    [{ name: 'x'.repeat(101) }, 'name', 'nameTooLong'],
    [{ url: 'ftp://files.example.com' }, 'url', 'urlInvalid'],
    [{ url: 'jellyfin.example.com' }, 'url', 'urlInvalid'],
    [{ url: `https://example.com/${'a'.repeat(2048)}` }, 'url', 'urlTooLong'],
    [{ description: 'x'.repeat(501) }, 'description', 'descriptionTooLong'],
    [{ requiredGroups: 'g'.repeat(201) }, 'requiredGroups', 'groupTooLong'],
    [
      { requiredGroups: Array.from({ length: 51 }, (_, index) => `g${String(index)}`).join(',') },
      'requiredGroups',
      'tooManyGroups',
    ],
    [{ sortOrder: '1.5' }, 'sortOrder', 'sortOrderInvalid'],
    [{ sortOrder: '' }, 'sortOrder', 'sortOrderInvalid'],
    [{ sortOrder: '2147483648' }, 'sortOrder', 'sortOrderInvalid'],
  ] as const)('rejects %o with the "%s" error %s', (overrides, field, message) => {
    expect(issueMessages(formValues(overrides))[field]).toBe(message);
  });

  it('requires a valid dashboard-icons name in DASHBOARD_ICON mode', () => {
    expect(issueMessages(formValues({ iconMode: 'DASHBOARD_ICON', iconRef: 'Jelly Fin' }))).toEqual(
      {
        iconRef: 'dashboardIconInvalid',
      },
    );
    expect(
      appFormSchema.parse(formValues({ iconMode: 'DASHBOARD_ICON', iconRef: ' jellyfin ' }))
        .iconRef,
    ).toBe('jellyfin');
  });

  it('requires an http(s) image URL in URL mode', () => {
    expect(issueMessages(formValues({ iconMode: 'URL', iconRef: '' }))).toEqual({
      iconRef: 'iconUrlInvalid',
    });
    expect(
      appFormSchema.parse(formValues({ iconMode: 'URL', iconRef: 'https://cdn.example.com/a.png' }))
        .iconRef,
    ).toBe('https://cdn.example.com/a.png');
  });

  it('drops a leftover icon reference in AUTO and UPLOAD modes', () => {
    expect(
      appFormSchema.parse(formValues({ iconMode: 'UPLOAD', iconRef: 'jellyfin' })).iconRef,
    ).toBeNull();
  });

  it('prefills the form from an existing app', () => {
    const app: AdminApp = {
      id: '1',
      name: 'Jellyfin',
      url: 'https://jellyfin.example.com',
      description: 'Movies',
      requiredGroups: ['jellyfin_user', 'media'],
      sortOrder: 3,
      openInNewTab: true,
      icon: { mode: 'DASHBOARD_ICON', ref: 'jellyfin', imageUrl: null, updatedAt: null },
    };

    expect(toAppFormValues(app)).toEqual({
      name: 'Jellyfin',
      url: 'https://jellyfin.example.com',
      description: 'Movies',
      requiredGroups: 'jellyfin_user, media',
      sortOrder: '3',
      openInNewTab: true,
      iconMode: 'DASHBOARD_ICON',
      iconRef: 'jellyfin',
    });
  });
});
