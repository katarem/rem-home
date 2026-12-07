import { useId, type ChangeEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { z } from 'zod';

import { FormField } from '@/components/FormField';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/Dialog';
import { Select } from '@/components/ui/Select';
import { supportedLanguages } from '@/locales/resources';

import { changeLanguagePreference, readLanguagePreference } from './language';
import { applyTheme, readThemePreference, saveThemePreference, themePreferences } from './theme';

const themePreferenceSchema = z.enum(themePreferences);
const languagePreferenceSchema = z.enum(['system', ...supportedLanguages]);

type PreferencesDialogProps = {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  /** Where focus goes after closing; the default returns it to the element focused when it opened. */
  onCloseAutoFocus?: (event: Event) => void;
};

/**
 * Per-browser preferences: theme and language. Each change applies and is stored at once (no Save
 * button); the fields are mounted on every opening, so they always start from the stored values.
 */
export function PreferencesDialog({
  open,
  onOpenChange,
  onCloseAutoFocus,
}: PreferencesDialogProps) {
  const { t, i18n } = useTranslation();
  const id = useId();

  function onThemeChange(event: ChangeEvent<HTMLSelectElement>) {
    const preference = themePreferenceSchema.parse(event.target.value);
    saveThemePreference(preference);
    applyTheme(preference);
  }

  function onLanguageChange(event: ChangeEvent<HTMLSelectElement>) {
    void changeLanguagePreference(i18n, languagePreferenceSchema.parse(event.target.value));
  }

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent onCloseAutoFocus={onCloseAutoFocus}>
        <DialogHeader>
          <DialogTitle>{t('preferences.title')}</DialogTitle>
          <DialogDescription>{t('preferences.description')}</DialogDescription>
        </DialogHeader>
        <div className="grid gap-4">
          <FormField id={`${id}-theme`} label={t('preferences.theme.label')}>
            {(control) => (
              <Select {...control} defaultValue={readThemePreference()} onChange={onThemeChange}>
                <option value="system">{t('preferences.theme.system')}</option>
                <option value="light">{t('preferences.theme.light')}</option>
                <option value="dark">{t('preferences.theme.dark')}</option>
              </Select>
            )}
          </FormField>
          <FormField id={`${id}-language`} label={t('preferences.language.label')}>
            {(control) => (
              <Select
                {...control}
                defaultValue={readLanguagePreference()}
                onChange={onLanguageChange}
              >
                <option value="system">{t('preferences.language.system')}</option>
                <option value="en" lang="en">
                  {t('preferences.language.en')}
                </option>
                <option value="es" lang="es">
                  {t('preferences.language.es')}
                </option>
              </Select>
            )}
          </FormField>
        </div>
      </DialogContent>
    </Dialog>
  );
}
