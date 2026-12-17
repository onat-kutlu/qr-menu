import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { createUser, deactivateUser, getAllCompanies, getApiErrorMessage, getUsers, updateUserRole } from '../lib/api-client';
import { toast } from 'sonner';
import { getRoleLabel, useLocale } from '../lib/i18n';
import { Pager, ResourceTable, ResourceToolbar } from '../components/ResourceTable';
import { useAuthStore } from '../lib/auth-store';
import { useDebouncedValue } from '../lib/use-debounced-value';

export function UsersPage() {
  const [page, setPage] = useState(0);
  const [search, setSearch] = useState('');
  const debouncedSearch = useDebouncedValue(search);
  const [newUser, setNewUser] = useState({ email: '', password: '', companyId: '', role: 'COMPANY_USER' });
  const queryClient = useQueryClient();
  const { t } = useLocale();
  const isSuperAdmin = useAuthStore((state) => state.session?.highestRole === 'SUPER_ADMIN');
  const query = useQuery({ queryKey: ['admin-users', page, debouncedSearch], queryFn: () => getUsers(page, debouncedSearch) });
  const companiesQuery = useQuery({ queryKey: ['admin-user-companies'], queryFn: () => getAllCompanies() });
  const invalidate = () => queryClient.invalidateQueries({ queryKey: ['admin-users'] });
  const createMutation = useMutation({
    mutationFn: () => createUser({ email: newUser.email, password: newUser.password, companyId: Number(newUser.companyId), role: newUser.role }),
    onSuccess: () => { setNewUser({ email: '', password: '', companyId: '', role: 'COMPANY_USER' }); invalidate(); toast.success(t('users.created')); },
    onError: (error) => toast.error(getApiErrorMessage(error, t('common.error'))),
  });
  const deactivateMutation = useMutation({
    mutationFn: deactivateUser,
    onSuccess: () => { invalidate(); toast.success(t('users.deactivated')); },
    onError: (error) => toast.error(getApiErrorMessage(error, t('common.error'))),
  });
  const roleMutation = useMutation({
    mutationFn: ({ id, companyId, role }: { id: number; companyId: number; role: string }) => updateUserRole(id, companyId, role),
    onSuccess: () => { invalidate(); toast.success(t('users.roleUpdated')); },
    onError: (error) => toast.error(getApiErrorMessage(error, t('common.error'))),
  });

  return <section className="space-y-6">
    <div><p className="text-sm uppercase tracking-[0.2em] text-cyan-300">{t('common.management')}</p><h1 className="mt-2 text-3xl font-semibold">{t('nav.users')}</h1><p className="mt-2 text-slate-400">{t('users.description')}</p></div>
    <div className="glass-card rounded-2xl border border-slate-700/70 p-4 sm:p-5">
      {isSuperAdmin && <form onSubmit={(event) => { event.preventDefault(); createMutation.mutate(); }} className="mb-5 grid items-end gap-3 sm:grid-cols-2 xl:grid-cols-4">
        <label className="min-w-0"><span className="field-label">{t('common.email')}</span><input required type="email" value={newUser.email} onChange={(event) => setNewUser({ ...newUser, email: event.target.value })} placeholder={t('users.emailPlaceholder')} className="field-control mt-1.5 text-sm" /></label>
        <label className="min-w-0"><span className="field-label">{t('users.temporaryPassword')}</span><input required minLength={8} type="password" value={newUser.password} onChange={(event) => setNewUser({ ...newUser, password: event.target.value })} placeholder={t('users.temporaryPassword')} className="field-control mt-1.5 text-sm" /></label>
        <label className="min-w-0"><span className="field-label">{t('company.company')}</span><select required value={newUser.companyId} onChange={(event) => setNewUser({ ...newUser, companyId: event.target.value })} className="field-control mt-1.5 text-sm"><option value="">{t('users.selectCompany')}</option>{companiesQuery.data?.map((company) => <option key={company.id} value={company.id}>{company.name}</option>)}</select></label>
        <div className="grid min-w-0 gap-2 sm:grid-cols-[minmax(0,1fr)_auto]"><label className="min-w-0"><span className="field-label">{t('common.role')}</span><select value={newUser.role} onChange={(event) => setNewUser({ ...newUser, role: event.target.value })} className="field-control mt-1.5 text-sm"><option value="COMPANY_USER">{t('users.companyUser')}</option><option value="COMPANY_ADMIN">{t('users.companyAdmin')}</option></select></label><button disabled={createMutation.isPending} className="self-end rounded-lg bg-cyan-400 px-3 py-2.5 text-sm font-semibold text-slate-950">{t('common.create')}</button></div>
      </form>}
      <ResourceToolbar search={search} onSearch={(value) => { setSearch(value); setPage(0); }} placeholder={t('users.searchPlaceholder')} />
      <div className="mt-5">
        {query.isLoading ? <p className="text-slate-400">{t('common.loading')}</p> : query.isError ? <p className="text-red-200">{t('common.error')}</p> : <ResourceTable headers={[t('users.columns.user'), t('users.columns.companies'), t('common.status'), t('users.columns.roleAction'), t('users.columns.emailVerification')]} empty={!query.data?.items.length}>
          {query.data?.items.map((user) => {
            const isPlatformRole = Boolean(user.globalRole);
            return <tr key={user.id} className="border-t border-slate-800">
              <td className="px-4 py-3"><p className="font-medium">{user.fullName || '-'}</p><p className="text-xs text-slate-500">{user.email}</p></td>
              <td className="px-4 py-3 text-slate-400">{user.companies.map((item) => `${item.name} (${getRoleLabel(item.role, t)})`).join(', ') || '-'}</td>
              <td className="px-4 py-3">{user.isActive ? <span className="text-emerald-300">{t('common.active')}</span> : <span className="text-red-300">{t('common.inactive')}</span>}</td>
              <td className="px-4 py-3"><div className="flex flex-wrap items-center gap-2">{isPlatformRole ? <span className="text-cyan-200">{getRoleLabel(user.globalRole, t)}</span> : isSuperAdmin ? user.companies.map((company) => <label key={company.id} className="flex items-center gap-1 text-xs"><span className="max-w-24 truncate text-slate-400">{company.name}</span><select aria-label={`${company.name} ${t('common.role')}`} value={company.role} onChange={(event) => roleMutation.mutate({ id: user.id, companyId: company.id, role: event.target.value })} className="rounded border border-slate-700 bg-slate-950 px-2 py-1 text-xs"><option value="COMPANY_USER">{t('users.companyUser')}</option><option value="COMPANY_ADMIN">{t('users.companyAdmin')}</option></select></label>) : <span className="text-slate-400">{user.companies.map((company) => getRoleLabel(company.role, t)).join(', ') || '-'}</span>}{isSuperAdmin && user.isActive && <button onClick={() => window.confirm(t('users.deactivateConfirm')) && deactivateMutation.mutate(user.id)} className="rounded border border-red-400/40 px-2 py-1 text-xs text-red-200">{t('common.deactivate')}</button>}</div></td>
              <td className="px-4 py-3 text-slate-400">{user.emailVerified ? t('common.verified') : t('common.notVerified')}</td>
            </tr>;
          })}
        </ResourceTable>}
      </div>
      {query.data && <div className="mt-4"><Pager page={query.data.page} totalPages={query.data.totalPages} onPage={setPage} /></div>}
    </div>
  </section>;
}
