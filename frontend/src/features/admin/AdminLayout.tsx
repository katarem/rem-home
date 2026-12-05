import { ArrowLeft } from 'lucide-react';
import type { ReactNode } from 'react';
import { useTranslation } from 'react-i18next';
import { Link, NavLink } from 'react-router';

import { buttonVariants } from '@/components/ui/buttonVariants';
import { cn } from '@/lib/cn';

type AdminLayoutProps = {
  /** The active admin page (the router outlet in the app). */
  children: ReactNode;
};

const SECTIONS = [
  { to: '/admin/apps', labelKey: 'nav.apps' },
  { to: '/admin/settings', labelKey: 'nav.settings' },
] as const;

/** Shell of the administration area: title, link back to the launcher and section navigation. */
export function AdminLayout({ children }: AdminLayoutProps) {
  const { t } = useTranslation('admin');

  return (
    <div className="flex min-h-dvh flex-col">
      <header className="border-b">
        <div className="mx-auto flex w-full max-w-5xl flex-wrap items-center justify-between gap-4 px-4 py-4 sm:px-6">
          <p className="text-lg font-semibold tracking-tight">{t('title')}</p>
          <Link to="/" className={buttonVariants({ variant: 'ghost', size: 'sm' })}>
            <ArrowLeft aria-hidden="true" />
            {t('backToHome')}
          </Link>
        </div>
        <nav aria-label={t('nav.label')} className="mx-auto w-full max-w-5xl px-4 sm:px-6">
          <ul className="flex gap-1">
            {SECTIONS.map((section) => (
              <li key={section.to}>
                <NavLink
                  to={section.to}
                  className={({ isActive }) =>
                    cn(
                      '-mb-px inline-flex h-10 items-center border-b-2 px-3 text-sm font-medium outline-none focus-visible:ring-[3px] focus-visible:ring-ring/50',
                      isActive
                        ? 'border-primary text-foreground'
                        : 'border-transparent text-muted-foreground hover:text-foreground',
                    )
                  }
                >
                  {t(section.labelKey)}
                </NavLink>
              </li>
            ))}
          </ul>
        </nav>
      </header>
      <main className="mx-auto w-full max-w-5xl flex-1 px-4 py-8 sm:px-6">{children}</main>
    </div>
  );
}
