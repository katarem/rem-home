import { z } from 'zod';

import type { AdminApp, AppRequest } from './adminAppTypes';
import { iconModes } from './adminAppTypes';

// Limits of `AppRequest` in the REST contract; the server validates them again.
const NAME_MAX_LENGTH = 100;
const URL_MAX_LENGTH = 2048;
const DESCRIPTION_MAX_LENGTH = 500;
const GROUPS_MAX_COUNT = 50;
const GROUP_NAME_MAX_LENGTH = 200;
const INT32_MIN = -2_147_483_648;
const INT32_MAX = 2_147_483_647;
const INTEGER_PATTERN = /^[+-]?\d+$/;
const DASHBOARD_ICON_PATTERN = /^[a-z0-9-]{1,100}$/;
// Group names cannot contain commas or whitespace, so both work as separators in the text field.
const GROUP_SEPARATOR = /[\s,]+/;

/** Validation messages are translation keys under `admin:appForm.errors`. */
export const appFormErrorKeys = [
  'nameRequired',
  'nameTooLong',
  'urlInvalid',
  'urlTooLong',
  'descriptionTooLong',
  'groupTooLong',
  'tooManyGroups',
  'sortOrderInvalid',
  'dashboardIconInvalid',
  'iconUrlInvalid',
] as const;
export type AppFormErrorKey = (typeof appFormErrorKeys)[number];

export function isAppFormErrorKey(value: unknown): value is AppFormErrorKey {
  return appFormErrorKeys.some((key) => key === value);
}

function error(key: AppFormErrorKey) {
  return { error: key };
}

function isHttpUrl(value: string): boolean {
  if (!URL.canParse(value)) {
    return false;
  }
  const { protocol } = new URL(value);
  return protocol === 'http:' || protocol === 'https:';
}

function parseGroups(value: string): string[] {
  const groups = value.split(GROUP_SEPARATOR).filter((group) => group !== '');
  return [...new Set(groups)];
}

/** Form values (what the inputs hold) → `AppRequest` (what the API expects). */
export const appFormSchema = z
  .object({
    name: z
      .string()
      .trim()
      .min(1, error('nameRequired'))
      .max(NAME_MAX_LENGTH, error('nameTooLong')),
    url: z
      .string()
      .trim()
      .max(URL_MAX_LENGTH, error('urlTooLong'))
      .refine(isHttpUrl, error('urlInvalid')),
    description: z.string().trim().max(DESCRIPTION_MAX_LENGTH, error('descriptionTooLong')),
    requiredGroups: z
      .string()
      .transform(parseGroups)
      .refine((groups) => groups.length <= GROUPS_MAX_COUNT, error('tooManyGroups'))
      .refine(
        (groups) => groups.every((group) => group.length <= GROUP_NAME_MAX_LENGTH),
        error('groupTooLong'),
      ),
    sortOrder: z
      .string()
      .trim()
      .regex(INTEGER_PATTERN, error('sortOrderInvalid'))
      .transform(Number)
      .refine((value) => value >= INT32_MIN && value <= INT32_MAX, error('sortOrderInvalid')),
    openInNewTab: z.boolean(),
    iconMode: z.enum(iconModes),
    iconRef: z.string().trim(),
  })
  .superRefine((values, context) => {
    if (values.iconMode === 'DASHBOARD_ICON' && !DASHBOARD_ICON_PATTERN.test(values.iconRef)) {
      context.addIssue({ code: 'custom', path: ['iconRef'], message: 'dashboardIconInvalid' });
    }
    if (
      values.iconMode === 'URL' &&
      (values.iconRef.length > URL_MAX_LENGTH || !isHttpUrl(values.iconRef))
    ) {
      context.addIssue({ code: 'custom', path: ['iconRef'], message: 'iconUrlInvalid' });
    }
  })
  .transform(({ iconRef, ...values }): AppRequest => ({
    ...values,
    // Only DASHBOARD_ICON and URL carry a reference; the API rejects one for AUTO and UPLOAD.
    iconRef: values.iconMode === 'DASHBOARD_ICON' || values.iconMode === 'URL' ? iconRef : null,
  }));

export type AppFormValues = z.input<typeof appFormSchema>;

/** Initial form values: empty for a new app, or the current values of the app being edited. */
export function toAppFormValues(app?: AdminApp): AppFormValues {
  if (app === undefined) {
    return {
      name: '',
      url: '',
      description: '',
      requiredGroups: '',
      sortOrder: '0',
      openInNewTab: false,
      iconMode: 'AUTO',
      iconRef: '',
    };
  }
  return {
    name: app.name,
    url: app.url,
    description: app.description,
    requiredGroups: app.requiredGroups.join(', '),
    sortOrder: String(app.sortOrder),
    openInNewTab: app.openInNewTab,
    iconMode: app.icon.mode,
    iconRef: app.icon.ref ?? '',
  };
}
