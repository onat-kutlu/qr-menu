import { useEffect, useMemo, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { assignRestaurantUser, createCompanyUser, deactivateRestaurantAssignment, getApiErrorMessage, getCompanyUsers, getRestaurantAssignments, getRestaurantPermissions, updateRestaurantAssignment } from '../lib/api-client';
import { ResourceTable } from '../components/ResourceTable';
import { toast } from 'sonner';
import { getRoleLabel, useLocale } from '../lib/i18n';
import { useCompanyWorkspace } from '../lib/use-company-workspace';
import type { RestaurantPermission, RestaurantUserAssignment } from '../lib/types';

export function CompanyUsersPage() {
  const { t } = useLocale();
  const workspace = useCompanyWorkspace();
  const [form, setForm] = useState({ email: '', password: '', firstName: '', lastName: '' });
  const [assignmentDraft, setAssignmentDraft] = useState({ userId: '', restaurantId: '', permissions: [] as RestaurantPermission[] });
  const queryClient = useQueryClient();
  const companyId = workspace.selectedCompanyId;
  const query = useQuery({ queryKey: ['my-company-users', companyId], queryFn: () => getCompanyUsers(companyId as number), enabled: Boolean(companyId) });
  const assignmentsQuery = useQuery({ queryKey: ['restaurant-assignments', companyId], queryFn: () => getRestaurantAssignments(companyId as number), enabled: Boolean(companyId) && workspace.canManageCompany });
  const permissionsQuery = useQuery({ queryKey: ['restaurant-permissions', companyId], queryFn: () => getRestaurantPermissions(companyId as number), enabled: Boolean(companyId) && workspace.canManageCompany });
  const assignableUsers = useMemo(() => (query.data || []).filter((user) => user.companies.some((company) => company.id === companyId && company.role === 'COMPANY_USER')), [query.data, companyId]);
  const invalidateAssignments = () => queryClient.invalidateQueries({ queryKey: ['restaurant-assignments', companyId] });
  const mutation = useMutation({
    mutationFn: () => createCompanyUser(companyId as number, form),
    onSuccess: () => { setForm({ email: '', password: '', firstName: '', lastName: '' }); queryClient.invalidateQueries({ queryKey: ['my-company-users', companyId] }); toast.success(t('company.employeeCreated')); },
    onError: (error) => toast.error(getApiErrorMessage(error, t('common.error'))),
  });
  const assignmentMutation = useMutation({
    mutationFn: () => assignRestaurantUser(companyId as number, { restaurantId: Number(assignmentDraft.restaurantId), userId: Number(assignmentDraft.userId), permissions: assignmentDraft.permissions }),
    onSuccess: () => { setAssignmentDraft({ userId: '', restaurantId: '', permissions: [] }); invalidateAssignments(); toast.success(t('company.assignmentCreated')); },
    onError: (error) => toast.error(getApiErrorMessage(error, t('common.error'))),
  });
  const permissionMutation = useMutation({
    mutationFn: ({ id, permissions }: { id: number; permissions: RestaurantPermission[] }) => updateRestaurantAssignment(companyId as number, id, permissions),
    onSuccess: () => { invalidateAssignments(); toast.success(t('company.assignmentUpdated')); },
    onError: (error) => toast.error(getApiErrorMessage(error, t('common.error'))),
  });
  const deactivateMutation = useMutation({
    mutationFn: (id: number) => deactivateRestaurantAssignment(companyId as number, id),
    onSuccess: () => { invalidateAssignments(); toast.success(t('company.assignmentRemoved')); },
    onError: (error) => toast.error(getApiErrorMessage(error, t('common.error'))),
  });

  return <section className="space-y-6">
    <div><h1 className="text-3xl font-semibold">{t('company.employees')}</h1><p className="mt-2 text-slate-400">{t('company.manageEmployees')}</p></div>
    <label className="block w-full md:max-w-md"><span className="field-label">{t('company.company')}</span><select aria-label={t('company.selectCompany')} value={companyId || ''} onChange={(event) => workspace.setSelectedCompanyId(Number(event.target.value))} className="field-control mt-1.5 text-sm"><option value="">{t('company.selectCompany')}</option>{workspace.companies.map((company) => <option key={company.id} value={company.id}>{company.name}</option>)}</select></label>
    {workspace.canManageCompany && <form onSubmit={(event) => { event.preventDefault(); if (companyId) mutation.mutate(); }} className="glass-card grid items-end gap-3 rounded-2xl border border-slate-700/70 p-4 sm:grid-cols-2 sm:p-5 xl:grid-cols-4">
      <label className="min-w-0"><span className="field-label">{t('company.email')}</span><input required type="email" placeholder={t('company.email')} value={form.email} onChange={(event) => setForm({ ...form, email: event.target.value })} className="field-control mt-1.5 text-sm" /></label>
      <label className="min-w-0"><span className="field-label">{t('company.tempPassword')}</span><input required minLength={8} type="password" placeholder={t('company.tempPassword')} value={form.password} onChange={(event) => setForm({ ...form, password: event.target.value })} className="field-control mt-1.5 text-sm" /></label>
      <label className="min-w-0"><span className="field-label">{t('company.firstName')}</span><input placeholder={t('company.firstName')} value={form.firstName} onChange={(event) => setForm({ ...form, firstName: event.target.value })} className="field-control mt-1.5 text-sm" /></label>
      <button disabled={mutation.isPending} className="rounded bg-cyan-400 px-3 py-2.5 text-sm font-semibold text-slate-950">{t('company.addEmployee')}</button>
    </form>}
    <section className="glass-card rounded-2xl border border-slate-700/70 p-4 sm:p-5">
      {query.isLoading ? <p className="text-slate-400">{t('common.loading')}</p> : query.isError ? <p className="text-red-200">{getApiErrorMessage(query.error, t('common.error'))}</p> : <ResourceTable headers={[t('common.user'), t('common.role'), t('common.status'), t('common.verified')]} empty={!query.data?.length}>{query.data?.map((user) => { const membership = user.companies.find((company) => company.id === companyId); return <tr key={user.id} className="border-t border-slate-800"><td className="px-4 py-3"><p>{user.fullName || '-'}</p><p className="text-xs text-slate-500">{user.email}</p></td><td className="px-4 py-3 text-slate-400">{getRoleLabel(membership?.role, t)}</td><td className="px-4 py-3">{user.isActive ? t('common.active') : t('common.inactive')}</td><td className="px-4 py-3 text-slate-400">{user.emailVerified ? t('common.verified') : t('common.pending')}</td></tr>; })}</ResourceTable>}
    </section>
    {workspace.canManageCompany && <section className="glass-card space-y-4 rounded-2xl border border-slate-700/70 p-4 sm:p-5">
      <div><h2 className="font-semibold">{t('company.assignments')}</h2><p className="mt-1 text-sm text-slate-400">{t('company.assignmentsDescription')}</p></div>
      <form onSubmit={(event) => { event.preventDefault(); assignmentMutation.mutate(); }} className="grid items-end gap-3 md:grid-cols-2">
        <label className="min-w-0"><span className="field-label">{t('common.user')}</span><select required aria-label={t('common.user')} value={assignmentDraft.userId} onChange={(event) => setAssignmentDraft({ ...assignmentDraft, userId: event.target.value })} className="field-control mt-1.5 text-sm"><option value="">{t('company.selectEmployee')}</option>{assignableUsers.map((user) => <option key={user.id} value={user.id}>{user.email}</option>)}</select></label>
        <label className="min-w-0"><span className="field-label">{t('company.restaurants')}</span><select required aria-label={t('company.restaurants')} value={assignmentDraft.restaurantId} onChange={(event) => setAssignmentDraft({ ...assignmentDraft, restaurantId: event.target.value })} className="field-control mt-1.5 text-sm"><option value="">{t('company.selectRestaurant')}</option>{workspace.restaurants.map((restaurant) => <option key={restaurant.id} value={restaurant.id}>{restaurant.name}</option>)}</select></label>
        <PermissionChecks permissions={permissionsQuery.data || []} selected={assignmentDraft.permissions} onChange={(permissions) => setAssignmentDraft({ ...assignmentDraft, permissions })} />
        <button disabled={assignmentMutation.isPending || !assignmentDraft.permissions.length} className="rounded bg-cyan-400 px-3 py-2 text-sm font-semibold text-slate-950 disabled:opacity-40">{t('company.assign')}</button>
      </form>
      {assignmentsQuery.isLoading ? <p className="text-slate-400">{t('common.loading')}</p> : assignmentsQuery.isError ? <p className="text-red-200">{getApiErrorMessage(assignmentsQuery.error, t('common.error'))}</p> : <ResourceTable headers={[t('common.user'), t('company.restaurants'), t('company.permissions'), t('common.status'), t('common.action')]} empty={!assignmentsQuery.data?.length}>{assignmentsQuery.data?.map((assignment) => <AssignmentRow key={assignment.id} assignment={assignment} availablePermissions={permissionsQuery.data || []} saving={permissionMutation.isPending && permissionMutation.variables?.id === assignment.id} onSave={(permissions) => permissionMutation.mutate({ id: assignment.id, permissions })} onRemove={() => window.confirm(t('company.removeAssignmentConfirm')) && deactivateMutation.mutate(assignment.id)} />)}</ResourceTable>}
    </section>}
  </section>;
}

function PermissionChecks({ permissions, selected, onChange }: { permissions: RestaurantPermission[]; selected: RestaurantPermission[]; onChange: (permissions: RestaurantPermission[]) => void }) {
  const { t } = useLocale();
  return <fieldset className="flex flex-wrap gap-3 md:col-span-2"><legend className="field-label mb-2">{t('company.permissions')}</legend>{permissions.map((permission) => <label key={permission} className="flex min-h-11 items-center gap-2 rounded-lg border border-slate-700 px-3 py-2 text-xs"><input className="min-h-0" type="checkbox" checked={selected.includes(permission)} onChange={(event) => onChange(event.target.checked ? [...selected, permission] : selected.filter((item) => item !== permission))} />{permission}</label>)}</fieldset>;
}

function AssignmentRow({ assignment, availablePermissions, saving, onSave, onRemove }: { assignment: RestaurantUserAssignment; availablePermissions: RestaurantPermission[]; saving: boolean; onSave: (permissions: RestaurantPermission[]) => void; onRemove: () => void }) {
  const { t } = useLocale();
  const [draft, setDraft] = useState<RestaurantPermission[]>(assignment.permissions);
  const [editing, setEditing] = useState(false);
  useEffect(() => { setDraft(assignment.permissions); setEditing(false); }, [assignment.updatedAt, assignment.permissions]);
  return <tr className="border-t border-slate-800">
    <td className="px-4 py-3">{assignment.userEmail}</td>
    <td className="px-4 py-3">{assignment.restaurantName}</td>
    <td className="px-4 py-3 text-xs text-slate-400">{editing ? <PermissionChecks permissions={availablePermissions} selected={draft} onChange={setDraft} /> : assignment.permissions.join(', ')}</td>
    <td className="px-4 py-3">{assignment.active ? t('common.active') : t('common.inactive')}</td>
    <td className="px-4 py-3">{assignment.active && <div className="flex flex-wrap gap-2">{editing ? <><button disabled={!draft.length || saving} onClick={() => onSave(draft)} className="rounded border border-cyan-400/40 px-2 py-1 text-xs text-cyan-200">{t('common.save')}</button><button onClick={() => { setDraft(assignment.permissions); setEditing(false); }} className="rounded border border-slate-700 px-2 py-1 text-xs">{t('common.cancel')}</button></> : <button onClick={() => setEditing(true)} className="rounded border border-slate-700 px-2 py-1 text-xs">{t('company.changePermissions')}</button>}<button onClick={onRemove} className="rounded border border-red-400/40 px-2 py-1 text-xs text-red-200">{t('common.remove')}</button></div>}</td>
  </tr>;
}
