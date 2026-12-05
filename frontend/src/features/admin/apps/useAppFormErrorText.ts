import { useTranslation } from 'react-i18next';

import { isAppFormErrorKey } from './appFormSchema';

/** Translates the validation message keys produced by `appFormSchema`. */
export function useAppFormErrorText(): (message: string | undefined) => string | undefined {
  const { t } = useTranslation('admin');
  return (message) =>
    message === undefined
      ? undefined
      : t(`appForm.errors.${isAppFormErrorKey(message) ? message : 'invalid'}`);
}
