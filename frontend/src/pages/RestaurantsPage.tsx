import { useEffect, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { getApiErrorMessage, getRestaurants, updateRestaurant } from '../lib/api-client';
import { getStatusLabel, useLocale } from '../lib/i18n';
import { toast } from 'sonner';
import { Pager, ResourceTable, ResourceToolbar } from '../components/ResourceTable';
import { useDebouncedValue } from '../lib/use-debounced-value';
import type { Restaurant } from '../lib/types';
import { SlugDisplay, SlugHelp } from '../components/SlugHelp';

export function RestaurantsPage() {
  const { t } = useLocale();
  const [page, setPage] = useState(0);
  const [search, setSearch] = useState('');
  const debouncedSearch = useDebouncedValue(search);
  const [status, setStatus] = useState('');
  const queryClient = useQueryClient();
  const query = useQuery({ queryKey: ['admin-restaurants', page, debouncedSearch, status], queryFn: () => getRestaurants(page, debouncedSearch, status) });
  const mutation = useMutation({
    mutationFn: ({ id, nextStatus, quota }: { id: number; nextStatus: string; quota: number }) => updateRestaurant(id, { status: nextStatus, monthlyUploadQuota: quota }),
    onSuccess: () => { queryClient.invalidateQueries({ queryKey: ['admin-restaurants'] }); toast.success(t('restaurants.updated')); },
    onError: (error) => toast.error(getApiErrorMessage(error, t('common.error'))),
  });

  return <section className="space-y-6">
    <header><p className="text-sm uppercase tracking-[0.2em] text-cyan-300">{t('common.management')}</p><h1 className="mt-2 text-3xl font-semibold">{t('nav.restaurants')}</h1><p className="mt-2 text-slate-400">{t('restaurants.description')}</p></header>
    <section className="glass-card rounded-2xl border border-slate-700/70 p-4 sm:p-5">
      <div className="flex flex-col gap-3 md:flex-row md:items-end md:justify-between"><ResourceToolbar search={search} onSearch={(value) => { setSearch(value); setPage(0); }} placeholder={t('restaurants.searchPlaceholder')} /><label className="w-full min-w-0 md:max-w-xs"><span className="field-label">{t('common.status')}</span><select value={status} onChange={(event) => { setStatus(event.target.value); setPage(0); }} className="field-control mt-1.5 text-sm text-slate-300"><option value="">{t('restaurants.allStatuses')}</option><option value="PENDING_APPROVAL">{t('status.PENDING_APPROVAL')}</option><option value="ACTIVE">{t('status.ACTIVE')}</option><option value="INACTIVE">{t('status.INACTIVE')}</option></select></label></div>
      <div className="mt-5">{query.isLoading ? <p className="text-slate-400">{t('common.loading')}</p> : query.isError ? <p className="text-red-200">{getApiErrorMessage(query.error, t('common.error'))}</p> : <ResourceTable headers={[t('restaurants.columns.restaurant'), <span className="inline-flex items-center gap-1.5">{t('restaurants.columns.slug')} <SlugHelp /></span>, t('common.status'), t('restaurants.columns.quota'), t('restaurants.columns.action')]} empty={!query.data?.items.length}>
        {query.data?.items.map((restaurant) => <RestaurantDraftRow key={restaurant.id} restaurant={restaurant} saving={mutation.isPending && mutation.variables?.id === restaurant.id} onSave={(draft) => {
          if (!window.confirm(t('restaurants.saveConfirm'))) return;
          mutation.mutate(draft);
        }} />)}
      </ResourceTable>}</div>
      {query.data && <div className="mt-4"><Pager page={query.data.page} totalPages={query.data.totalPages} onPage={setPage} /></div>}
    </section>
  </section>;
}

function RestaurantDraftRow({ restaurant, saving, onSave }: { restaurant: Restaurant; saving: boolean; onSave: (draft: { id: number; nextStatus: string; quota: number }) => void }) {
  const { t } = useLocale();
  const [status, setStatus] = useState(restaurant.status);
  const [quota, setQuota] = useState(restaurant.monthlyUploadQuota);
  useEffect(() => { setStatus(restaurant.status); setQuota(restaurant.monthlyUploadQuota); }, [restaurant.status, restaurant.monthlyUploadQuota]);
  const dirty = status !== restaurant.status || quota !== restaurant.monthlyUploadQuota;
  const statusOptions = restaurant.status === 'PENDING_APPROVAL' ? ['PENDING_APPROVAL'] : ['ACTIVE', 'INACTIVE'];
  return <tr className="border-t border-slate-800">
    <td className="px-4 py-3 font-medium">{restaurant.name}</td>
    <td className="px-4 py-3 text-slate-400"><SlugDisplay value={restaurant.slug} /></td>
    <td className="px-4 py-3"><select aria-label={`${restaurant.name} ${t('common.status')}`} value={status} onChange={(event) => setStatus(event.target.value)} disabled={statusOptions.length === 1} className="rounded border border-slate-700 bg-slate-950 px-2 py-1 text-xs text-cyan-200">{statusOptions.map((value) => <option key={value} value={value}>{getStatusLabel(value, t)}</option>)}</select></td>
    <td className="px-4 py-3 text-slate-400"><input aria-label={`${restaurant.name} ${t('restaurants.columns.quota')}`} type="number" min="1" value={quota} onChange={(event) => setQuota(Number(event.target.value))} className="w-20 rounded border border-slate-700 bg-slate-950 px-2 py-1 text-xs" /> <span className="text-xs">({restaurant.monthlyUploadsUsed} {t('restaurants.quotaUsed')})</span></td>
    <td className="px-4 py-3"><div className="flex gap-2"><button disabled={!dirty || saving || quota < 1} onClick={() => onSave({ id: restaurant.id, nextStatus: status, quota })} className="rounded border border-cyan-400/40 px-2 py-1 text-xs text-cyan-200 disabled:opacity-40">{saving ? t('common.loading') : t('common.save')}</button><button disabled={!dirty || saving} onClick={() => { setStatus(restaurant.status); setQuota(restaurant.monthlyUploadQuota); }} className="rounded border border-slate-700 px-2 py-1 text-xs disabled:opacity-40">{t('common.cancel')}</button></div></td>
  </tr>;
}
