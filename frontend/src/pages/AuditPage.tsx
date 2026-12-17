import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { getApiErrorMessage, getAuditLogs } from '../lib/api-client';
import { getStatusLabel, useLocale } from '../lib/i18n';
import { Pager, ResourceTable } from '../components/ResourceTable';
import { useDebouncedValue } from '../lib/use-debounced-value';

export function AuditPage() {
  const { locale, t } = useLocale();
  const [page, setPage] = useState(0);
  const [action, setAction] = useState('');
  const debouncedAction = useDebouncedValue(action);
  const [status, setStatus] = useState('');
  const query = useQuery({ queryKey: ['admin-audit-logs', page, debouncedAction, status], queryFn: () => getAuditLogs(page, debouncedAction, status) });
  return <section className="space-y-6">
    <header><p className="text-sm uppercase tracking-[0.2em] text-cyan-300">{t('audit.title')}</p><h1 className="mt-2 text-3xl font-semibold">{t('audit.title')}</h1><p className="mt-2 text-slate-400">{t('audit.description')}</p></header>
    <section className="rounded-2xl border border-slate-800 bg-[#0d1424] p-5">
      <div className="grid gap-3 md:grid-cols-2"><input aria-label={t('audit.action')} value={action} onChange={(event) => { setAction(event.target.value); setPage(0); }} placeholder={t('audit.action')} className="rounded border border-slate-700 bg-slate-950 px-3 py-2 text-sm" /><select aria-label={t('common.status')} value={status} onChange={(event) => { setStatus(event.target.value); setPage(0); }} className="rounded border border-slate-700 bg-slate-950 px-3 py-2 text-sm"><option value="">{t('audit.allStatuses')}</option><option value="SUCCESS">{t('status.SUCCESS')}</option><option value="FAILURE">{t('status.FAILURE')}</option></select></div>
      <div className="mt-5">{query.isLoading ? <p className="text-slate-400">{t('common.loading')}</p> : query.isError ? <p className="text-red-200">{getApiErrorMessage(query.error, t('common.error'))}</p> : <ResourceTable headers={[t('common.time'), t('audit.action'), t('common.user'), t('audit.entity'), t('common.status'), t('audit.details')]} empty={!query.data?.items.length}>{query.data?.items.map((log) => <tr key={log.id} className="border-t border-slate-800"><td className="whitespace-nowrap px-4 py-3 text-slate-400">{log.createdAt ? new Date(log.createdAt).toLocaleString(locale === 'tr' ? 'tr-TR' : 'en-US') : '-'}</td><td className="px-4 py-3">{log.action}</td><td className="px-4 py-3 text-slate-400">{log.userEmail || '-'}</td><td className="px-4 py-3 text-slate-400">{log.entityType ? `${log.entityType}${log.entityId ? ` #${log.entityId}` : ''}` : '-'}</td><td className="px-4 py-3">{getStatusLabel(log.status, t)}</td><td className="max-w-md px-4 py-3 text-slate-400">{log.description || '-'}</td></tr>)}</ResourceTable>}</div>
      {query.data && <div className="mt-4"><Pager page={query.data.page} totalPages={query.data.totalPages} onPage={setPage} /></div>}
    </section>
  </section>;
}
