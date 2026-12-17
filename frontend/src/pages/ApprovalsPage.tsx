import { useEffect, useState, type ReactNode } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { approveMenu, approveRestaurant, approveSlugChange, getApiErrorMessage, getMenuApprovals, getRestaurantApprovals, getSlugChanges, previewMenu, publishMenu, rejectMenu, rejectRestaurant } from '../lib/api-client';
import { getStatusLabel, useLocale } from '../lib/i18n';
import { Pager, ResourceTable } from '../components/ResourceTable';
import { toast } from 'sonner';
import { SlugDisplay, SlugHelp } from '../components/SlugHelp';

export function ApprovalsPage() {
  const { t } = useLocale();
  const [menuPage, setMenuPage] = useState(0);
  const [restaurantPage, setRestaurantPage] = useState(0);
  const [slugPage, setSlugPage] = useState(0);
  const [status, setStatus] = useState('PENDING_APPROVAL');
  const [rejectMenuId, setRejectMenuId] = useState<number | null>(null);
  const [rejectReason, setRejectReason] = useState('');
  const [rejectCategory, setRejectCategory] = useState('OTHER');
  const [preview, setPreview] = useState<{ id: number; url: string } | null>(null);
  const queryClient = useQueryClient();
  const menuQuery = useQuery({ queryKey: ['admin-menu-approvals', menuPage, status], queryFn: () => getMenuApprovals(menuPage, status) });
  const restaurantQuery = useQuery({ queryKey: ['admin-restaurant-approvals', restaurantPage], queryFn: () => getRestaurantApprovals(restaurantPage) });
  const slugQuery = useQuery({ queryKey: ['admin-slug-changes', slugPage], queryFn: () => getSlugChanges(slugPage) });
  const invalidate = () => {
    queryClient.invalidateQueries({ queryKey: ['admin-menu-approvals'] });
    queryClient.invalidateQueries({ queryKey: ['admin-restaurant-approvals'] });
    queryClient.invalidateQueries({ queryKey: ['admin-slug-changes'] });
  };
  const mutationError = (error: unknown) => toast.error(getApiErrorMessage(error, t('common.error')));
  const menuApprove = useMutation({ mutationFn: approveMenu, onSuccess: () => { invalidate(); toast.success(t('approvals.pdfApprovedToast')); }, onError: mutationError });
  const menuPublish = useMutation({ mutationFn: publishMenu, onSuccess: () => { invalidate(); toast.success(t('approvals.pdfPublishedToast')); }, onError: mutationError });
  const menuPreview = useMutation({
    mutationFn: (id: number) => previewMenu(id).then((url) => ({ id, url })),
    onSuccess: (next) => setPreview(next),
    onError: mutationError,
  });
  const menuReject = useMutation({ mutationFn: ({ id, category, reason }: { id: number; category: string; reason: string }) => rejectMenu(id, category, reason), onSuccess: () => { setRejectMenuId(null); setRejectReason(''); invalidate(); toast.success(t('approvals.pdfRejectedToast')); }, onError: mutationError });
  const restaurantApprove = useMutation({ mutationFn: approveRestaurant, onSuccess: () => { invalidate(); toast.success(t('approvals.restaurantApprovedToast')); }, onError: mutationError });
  const restaurantReject = useMutation({ mutationFn: ({ id, reason }: { id: number; reason: string }) => rejectRestaurant(id, reason), onSuccess: () => { invalidate(); toast.success(t('approvals.restaurantRejectedToast')); }, onError: mutationError });
  const slugApprove = useMutation({ mutationFn: approveSlugChange, onSuccess: () => { invalidate(); toast.success(t('approvals.slugApprovedToast')); }, onError: mutationError });

  useEffect(() => () => { if (preview?.url) URL.revokeObjectURL(preview.url); }, [preview]);

  return <section className="space-y-6">
    <header><p className="text-sm uppercase tracking-[0.2em] text-cyan-300">{t('approvals.workflow')}</p><h1 className="mt-2 text-3xl font-semibold">{t('approvals.title')}</h1><p className="mt-2 text-slate-400">{t('approvals.description')}</p></header>
    <section className="glass-card rounded-2xl border border-slate-700/70 p-4 sm:p-5">
      <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-end"><h2 className="font-semibold">{t('approvals.pdfApprovals')}</h2><label className="w-full sm:max-w-xs"><span className="field-label">{t('common.status')}</span><select aria-label={t('common.status')} value={status} onChange={(event) => { setStatus(event.target.value); setMenuPage(0); }} className="field-control mt-1.5 text-sm text-slate-300"><option value="PENDING_APPROVAL">{t('approvals.pdfPending')}</option><option value="APPROVED">{t('approvals.pdfApproved')}</option><option value="REJECTED">{t('approvals.pdfRejected')}</option><option value="LIVE">{t('approvals.pdfLive')}</option></select></label></div>
      <div className="mt-5">{menuQuery.isLoading ? <p className="text-slate-400">{t('common.loading')}</p> : menuQuery.isError ? <p className="text-red-200">{getApiErrorMessage(menuQuery.error, t('common.error'))}</p> : <ResourceTable headers={[t('approvals.columns.restaurantId'), t('approvals.columns.language'), t('approvals.columns.version'), t('approvals.columns.file'), t('common.status'), t('approvals.columns.action')]} empty={!menuQuery.data?.items.length}>
        {menuQuery.data?.items.map((menu) => <tr key={menu.id} className="border-t border-slate-800"><td className="px-4 py-3">{menu.restaurantId}</td><td className="px-4 py-3 text-slate-400">{menu.language}</td><td className="px-4 py-3">v{menu.versionNumber}</td><td className="max-w-[220px] truncate px-4 py-3 text-slate-400">menu-{menu.id}.pdf</td><td className="px-4 py-3 text-cyan-200">{getStatusLabel(menu.status, t)}</td><td className="px-4 py-3"><div className="flex flex-wrap gap-2"><button disabled={menuPreview.isPending} onClick={() => menuPreview.mutate(menu.id)} className="rounded border border-cyan-400/40 px-2 py-1 text-xs text-cyan-200 disabled:opacity-40">{t('common.preview')}</button>{menu.status === 'PENDING_APPROVAL' && <><button onClick={() => menuApprove.mutate(menu.id)} className="rounded border border-emerald-400/40 px-2 py-1 text-xs text-emerald-200">{t('common.approve')}</button><button onClick={() => setRejectMenuId(menu.id)} className="rounded border border-red-400/40 px-2 py-1 text-xs text-red-200">{t('common.reject')}</button></>}{menu.status === 'APPROVED' && <button onClick={() => menuPublish.mutate(menu.id)} className="rounded border border-emerald-400/40 px-2 py-1 text-xs text-emerald-200">{t('common.publish')}</button>}</div></td></tr>)}
      </ResourceTable>}</div>
      {rejectMenuId && <form onSubmit={(event) => { event.preventDefault(); menuReject.mutate({ id: rejectMenuId, category: rejectCategory, reason: rejectReason }); }} className="mt-4 grid items-end gap-3 rounded-xl border border-red-400/30 bg-red-400/5 p-4 md:grid-cols-[minmax(180px,auto)_minmax(0,1fr)_auto]"><label className="min-w-0"><span className="field-label">{t('approvals.rejectCategory')}</span><select aria-label={t('approvals.rejectCategory')} value={rejectCategory} onChange={(event) => setRejectCategory(event.target.value)} className="field-control mt-1.5 text-sm"><option value="OTHER">{t('approvals.category.other')}</option><option value="UNREADABLE_FILE">{t('approvals.category.unreadable')}</option><option value="WRONG_RESTAURANT">{t('approvals.category.wrongRestaurant')}</option><option value="FILE_CORRUPTED">{t('approvals.category.corrupted')}</option><option value="POLICY_VIOLATION">{t('approvals.category.policy')}</option></select></label><label className="min-w-0"><span className="field-label">{t('approvals.rejectionReason')}</span><input required value={rejectReason} onChange={(event) => setRejectReason(event.target.value)} placeholder={t('approvals.reasonPlaceholder')} className="field-control mt-1.5 text-sm" /></label><div className="flex flex-wrap gap-2"><button className="rounded bg-red-400 px-3 py-2.5 text-sm font-semibold text-slate-950">{t('common.reject')}</button><button type="button" onClick={() => setRejectMenuId(null)} className="rounded border border-slate-700 px-3 py-2.5 text-sm">{t('common.cancel')}</button></div></form>}
      {menuQuery.data && <div className="mt-4"><Pager page={menuQuery.data.page} totalPages={menuQuery.data.totalPages} onPage={setMenuPage} /></div>}
    </section>

    <WorkflowSection title={t('approvals.restaurantApprovals')} loading={restaurantQuery.isLoading} error={restaurantQuery.isError ? getApiErrorMessage(restaurantQuery.error, t('common.error')) : undefined} empty={!restaurantQuery.data?.items.length} page={restaurantQuery.data?.page ?? 0} totalPages={restaurantQuery.data?.totalPages ?? 0} onPage={setRestaurantPage}>
      {restaurantQuery.data?.items.map((approval) => <WorkflowRow key={approval.requestId} label={<span className="inline-flex flex-wrap items-center gap-1">{approval.restaurant.name} (<SlugDisplay value={approval.restaurant.slug} />)</span>} actions={<><button onClick={() => restaurantApprove.mutate(approval.requestId)} className="rounded border border-emerald-400/40 px-2 py-1 text-xs text-emerald-200">{t('common.approve')}</button><button onClick={() => { const reason = window.prompt(t('approvals.rejectionReason')); if (reason) restaurantReject.mutate({ id: approval.requestId, reason }); }} className="rounded border border-red-400/40 px-2 py-1 text-xs text-red-200">{t('common.reject')}</button></>} />)}
    </WorkflowSection>
    <WorkflowSection title={<span className="inline-flex items-center gap-1.5">{t('approvals.slugChanges')} <SlugHelp /></span>} loading={slugQuery.isLoading} error={slugQuery.isError ? getApiErrorMessage(slugQuery.error, t('common.error')) : undefined} empty={!slugQuery.data?.items.length} page={slugQuery.data?.page ?? 0} totalPages={slugQuery.data?.totalPages ?? 0} onPage={setSlugPage}>
      {slugQuery.data?.items.map((change) => <WorkflowRow key={change.id} label={<span className="inline-flex flex-wrap items-center gap-2"><SlugDisplay value={change.currentSlug} /> <span aria-hidden="true">→</span> <SlugDisplay value={change.requestedSlug} /></span>} actions={<button onClick={() => slugApprove.mutate(change.id)} className="rounded border border-emerald-400/40 px-2 py-1 text-xs text-emerald-200">{t('common.approve')}</button>} />)}
    </WorkflowSection>
    {preview && <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 p-4" role="dialog" aria-modal="true" aria-label={t('common.preview')} onClick={() => setPreview(null)}><div className="flex h-[85vh] w-full max-w-5xl flex-col rounded-2xl border border-slate-700 bg-[#0d1424] p-4" onClick={(event) => event.stopPropagation()}><div className="mb-3 flex items-center justify-between"><h2 className="font-semibold">{t('common.preview')} #{preview.id}</h2><button onClick={() => setPreview(null)} className="rounded border border-slate-700 px-3 py-1 text-sm">{t('common.close')}</button></div><iframe title={`menu-${preview.id}`} src={preview.url} className="min-h-0 flex-1 rounded bg-white" /></div></div>}
  </section>;
}

function WorkflowSection({ title, children, loading, error, empty, page, totalPages, onPage }: { title: ReactNode; children: ReactNode; loading: boolean; error?: string; empty: boolean; page: number; totalPages: number; onPage: (page: number) => void }) {
  const { t } = useLocale();
  return <section className="glass-card rounded-2xl border border-slate-700/70 p-4 sm:p-5"><h2 className="font-semibold">{title}</h2><div className="mt-4 space-y-2">{loading ? <p className="text-slate-400">{t('common.loading')}</p> : error ? <p className="text-red-200">{error}</p> : empty ? <p className="rounded bg-slate-950/50 px-3 py-4 text-center text-sm text-slate-500">{t('table.empty')}</p> : children}</div>{!loading && !error && <div className="mt-4"><Pager page={page} totalPages={totalPages} onPage={onPage} /></div>}</section>;
}
function WorkflowRow({ label, actions }: { label: ReactNode; actions: ReactNode }) { return <div className="flex flex-col justify-between gap-3 rounded-lg bg-slate-950/50 px-3 py-3 text-sm sm:flex-row sm:items-center"><span className="min-w-0 overflow-wrap-anywhere">{label}</span><div className="flex shrink-0 flex-wrap gap-2">{actions}</div></div>; }
