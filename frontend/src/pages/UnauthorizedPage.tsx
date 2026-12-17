import { Link } from 'react-router-dom';
import { useLocale } from '../lib/i18n';
import { VersionFooter } from '../components/VersionFooter';

export function UnauthorizedPage() {
  const { t } = useLocale();
  return <main className="app-shell flex min-h-screen flex-col text-slate-100"><div className="flex flex-1 items-center justify-center px-4 py-12"><section className="glass-card max-w-md rounded-3xl border border-red-400/30 p-8 text-center"><h1 className="text-2xl font-semibold">{t('unauthorized.title')}</h1><p className="mt-3 text-slate-400">{t('unauthorized.description')}</p><Link className="mt-6 inline-block rounded-lg bg-cyan-400 px-4 py-2 font-semibold text-slate-950" to="/login">{t('login.submit')}</Link></section></div><VersionFooter /></main>;
}
