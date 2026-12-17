import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { createCompany, getApiErrorMessage, getCompanies, updateCompanyStatus } from '../lib/api-client';
import { toast } from 'sonner';
import { getStatusLabel, useLocale } from '../lib/i18n';
import { Pager, ResourceTable, ResourceToolbar } from '../components/ResourceTable';
import { useAuthStore } from '../lib/auth-store';
import { useDebouncedValue } from '../lib/use-debounced-value';
import { SlugDisplay, SlugHelp } from '../components/SlugHelp';

export function CompaniesPage() {
  const [page, setPage] = useState(0);
  const [search, setSearch] = useState('');
  const debouncedSearch = useDebouncedValue(search);
  const [newCompany, setNewCompany] = useState({ name: '', slug: '' });
  const queryClient = useQueryClient();
  const { t } = useLocale();
  const isSuperAdmin = useAuthStore((state) => state.session?.highestRole === 'SUPER_ADMIN');
  const query = useQuery({ queryKey: ['admin-companies', page, debouncedSearch], queryFn: () => getCompanies(page, debouncedSearch) });
  const createMutation = useMutation({
    mutationFn: () => createCompany(newCompany),
    onSuccess: () => { setNewCompany({ name: '', slug: '' }); queryClient.invalidateQueries({ queryKey: ['admin-companies'] }); toast.success(t('common.create')); },
    onError: (error) => toast.error(getApiErrorMessage(error, t('common.error'))),
  });
  const statusMutation = useMutation({
    mutationFn: ({ id, status }: { id: number; status: string }) => updateCompanyStatus(id, status),
    onSuccess: () => { queryClient.invalidateQueries({ queryKey: ['admin-companies'] }); toast.success(t('companies.statusUpdated')); },
    onError: (error) => toast.error(getApiErrorMessage(error, t('common.error'))),
  });

  return <section className="space-y-6">
    <div><p className="text-sm uppercase tracking-[0.2em] text-cyan-300">{t('common.management')}</p><h1 className="mt-2 text-3xl font-semibold">{t('nav.companies')}</h1><p className="mt-2 text-slate-400">{t('companies.description')}</p></div>
    <div className="glass-card rounded-2xl border border-slate-700/70 p-4 sm:p-5">
      {isSuperAdmin && <form onSubmit={(event) => { event.preventDefault(); createMutation.mutate(); }} className="mb-5 grid items-end gap-3 sm:grid-cols-2 lg:grid-cols-[1fr_1fr_auto]">
        <label className="min-w-0"><span className="field-label">{t('companies.columns.company')}</span><input required value={newCompany.name} onChange={(event) => setNewCompany({ ...newCompany, name: event.target.value })} placeholder={t('companies.namePlaceholder')} className="field-control mt-1.5 text-sm" /></label>
        <div className="min-w-0"><div className="flex items-center gap-1.5"><label htmlFor="company-slug" className="field-label">{t('companies.columns.slug')}</label><SlugHelp /></div><input id="company-slug" required pattern="[a-z0-9]+(?:-[a-z0-9]+)*" value={newCompany.slug} onChange={(event) => setNewCompany({ ...newCompany, slug: event.target.value })} placeholder={t('companies.slugPlaceholder')} className="field-control mt-1.5 text-sm" /></div>
        <button disabled={createMutation.isPending} className="rounded-lg bg-cyan-400 px-4 py-2.5 text-sm font-semibold text-slate-950 hover:bg-cyan-300">{t('common.create')}</button>
      </form>}
      <ResourceToolbar search={search} onSearch={(value) => { setSearch(value); setPage(0); }} placeholder={t('companies.searchPlaceholder')} />
      <div className="mt-5">{query.isLoading ? <p className="text-slate-400">{t('common.loading')}</p> : query.isError ? <p className="text-red-200">{t('common.error')}</p> : <ResourceTable headers={[t('companies.columns.company'), <span className="inline-flex items-center gap-1.5">{t('companies.columns.slug')} <SlugHelp /></span>, t('common.status'), t('companies.columns.action'), t('companies.columns.created')]} empty={!query.data?.items.length}>
  {query.data?.items.map((company) => <tr key={company.id} className="border-t border-slate-800"><td className="px-4 py-3 font-medium">{company.name}</td><td className="px-4 py-3 text-slate-400"><SlugDisplay value={company.slug} /></td><td className="px-4 py-3"><span className="rounded-full bg-cyan-400/10 px-2 py-1 text-xs text-cyan-200">{getStatusLabel(company.status, t)}</span></td><td className="px-4 py-3"><button onClick={() => statusMutation.mutate({ id: company.id, status: company.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE' })} className="rounded border border-slate-700 px-2 py-1 text-xs text-slate-200">{company.status === 'ACTIVE' ? t('companies.deactivate') : t('companies.activate')}</button></td><td className="px-4 py-3 text-slate-400">{company.createdAt ? new Date(company.createdAt).toLocaleDateString() : '-'}</td></tr>)}
      </ResourceTable>}</div>
      {query.data && <div className="mt-4"><Pager page={query.data.page} totalPages={query.data.totalPages} onPage={setPage} /></div>}
    </div>
  </section>;
}
