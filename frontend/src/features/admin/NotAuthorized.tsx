import { ShieldAlert } from 'lucide-react';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';

import { buttonVariants } from '@/components/ui/buttonVariants';

/** Shown to signed-in users without the administrator group who open an admin page. */
export function NotAuthorized() {
  const { t } = useTranslation('admin');

  return (
    <main className="mx-auto flex min-h-dvh max-w-md flex-col items-center justify-center gap-4 px-4 text-center">
      <ShieldAlert aria-hidden="true" className="size-10 text-muted-foreground" />
      <h1 className="text-2xl font-semibold tracking-tight">{t('notAuthorized.title')}</h1>
      <p className="text-muted-foreground">{t('notAuthorized.description')}</p>
      <Link to="/" className={buttonVariants()}>
        {t('backToHome')}
      </Link>
    </main>
  );
}
