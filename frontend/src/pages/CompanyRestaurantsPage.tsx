import { useState } from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { createRestaurant, getApiErrorMessage, uploadRestaurantLogo } from '../lib/api-client';
import { getStatusLabel, useLocale } from '../lib/i18n';
import { useCompanyWorkspace } from '../lib/use-company-workspace';
import { ResourceTable } from '../components/ResourceTable';
import { toast } from 'sonner';
import { SlugDisplay, SlugHelp } from '../components/SlugHelp';

export function CompanyRestaurantsPage() {
  const { t } = useLocale();
  const workspace = useCompanyWorkspace();
  const queryClient = useQueryClient();
  const [form, setForm] = useState({ name: '', slug: '', address: '', phone: '' });
  const [logoFiles, setLogoFiles] = useState<Record<number, File | undefined>>({});
  const createMutation = useMutation({
    mutationFn: () => createRestaurant({ companyId: workspace.selectedCompanyId as number, ...form }),
    onSuccess: () => { setForm({ name: '', slug: '', address: '', phone: '' }); queryClient.invalidateQueries({ queryKey: ['my-company-restaurants', workspace.selectedCompanyId] }); toast.success(t('company.restaurantCreated')); },
    onError: (error) => toast.error(getApiErrorMessage(error, t('common.error'))),
  });
  const logoMutation = useMutation({
    mutationFn: ({ restaurantId, logo }: { restaurantId: number; logo: File }) => uploadRestaurantLogo(restaurantId, logo),
    onSuccess: (_, { restaurantId }) => {
      setLogoFiles((current) => ({ ...current, [restaurantId]: undefined }));
      queryClient.invalidateQueries({ queryKey: ['my-company-restaurants', workspace.selectedCompanyId] });
      toast.success(t('company.logoUploaded'));
    },
    onError: (error) => toast.error(getApiErrorMessage(error, t('common.error'))),
  });

  return <section className="space-y-6">
    <div><h1 className="text-3xl font-semibold">{t('company.restaurants')}</h1><p className="mt-2 text-slate-400">{t('company.restaurantScope')}</p></div>
    <section className="glass-card rounded-2xl border border-slate-700/70 p-4 sm:p-5">
      <label className="block w-full md:max-w-md"><span className="field-label">{t('company.company')}</span><select value={workspace.selectedCompanyId || ''} onChange={(event) => workspace.setSelectedCompanyId(Number(event.target.value))} className="field-control mt-1.5 mb-4 text-sm"><option value="">{t('company.selectCompany')}</option>{workspace.companies.map((company) => <option key={company.id} value={company.id}>{company.name}</option>)}</select></label>
      {workspace.canManageCompany && <form onSubmit={(event) => { event.preventDefault(); if (workspace.selectedCompanyId) createMutation.mutate(); }} className="mb-5 grid gap-3 rounded-xl border border-slate-700/80 bg-slate-950/40 p-4 md:grid-cols-2">
        <label className="min-w-0"><span className="field-label">{t('company.restaurantName')}</span><input required value={form.name} onChange={(event) => setForm({ ...form, name: event.target.value })} placeholder={t('company.restaurantName')} className="field-control mt-1.5 text-sm" /></label>
        <div className="min-w-0"><div className="flex items-center gap-1.5"><label htmlFor="company-restaurant-slug" className="field-label">{t('company.restaurantSlug')}</label><SlugHelp /></div><input id="company-restaurant-slug" required pattern="[a-z0-9]+(?:-[a-z0-9]+)*" value={form.slug} onChange={(event) => setForm({ ...form, slug: event.target.value })} placeholder={t('company.restaurantSlug')} className="field-control mt-1.5 text-sm" /></div>
        <label className="min-w-0"><span className="field-label">{t('company.restaurantAddress')}</span><input value={form.address} onChange={(event) => setForm({ ...form, address: event.target.value })} placeholder={t('company.restaurantAddress')} className="field-control mt-1.5 text-sm" /></label>
        <label className="min-w-0"><span className="field-label">{t('company.restaurantPhone')}</span><input value={form.phone} onChange={(event) => setForm({ ...form, phone: event.target.value })} placeholder={t('company.restaurantPhone')} className="field-control mt-1.5 text-sm" /></label>
        <button disabled={createMutation.isPending || !workspace.selectedCompanyId} className="rounded bg-cyan-400 px-3 py-2.5 text-sm font-semibold text-slate-950 md:col-span-2">{t('company.createRestaurant')}</button>
      </form>}
      <ResourceTable headers={[t('restaurants.columns.restaurant'), <span className="inline-flex items-center gap-1.5">{t('restaurants.columns.slug')} <SlugHelp /></span>, t('common.status'), t('restaurants.columns.quota'), ...(workspace.canManageCompany ? [t('company.logo')] : [])]} empty={!workspace.restaurants.length}>
        {workspace.restaurants.map((restaurant) => <tr key={restaurant.id} className="border-t border-slate-800"><td className="px-4 py-3 font-medium">{restaurant.name}</td><td className="px-4 py-3 text-slate-400"><SlugDisplay value={restaurant.slug} /></td><td className="px-4 py-3 text-cyan-200">{getStatusLabel(restaurant.status, t)}</td><td className="px-4 py-3 text-slate-400">{restaurant.monthlyUploadsUsed} / {restaurant.monthlyUploadQuota}</td>{workspace.canManageCompany && <td className="min-w-56 px-4 py-3"><div className="flex flex-wrap items-center gap-2"><input aria-label={`${t('company.chooseLogo')} ${restaurant.name}`} accept="image/png,image/jpeg,image/webp" type="file" onChange={(event) => setLogoFiles((current) => ({ ...current, [restaurant.id]: event.target.files?.[0] }))} className="max-w-full text-xs sm:max-w-40" /><button disabled={logoMutation.isPending || !logoFiles[restaurant.id]} onClick={() => { const logo = logoFiles[restaurant.id]; if (logo) logoMutation.mutate({ restaurantId: restaurant.id, logo }); }} className="rounded border border-cyan-400/40 px-2 py-1 text-xs text-cyan-200 disabled:opacity-50">{t('company.uploadLogo')}</button></div></td>}</tr>)}
      </ResourceTable>
    </section>
  </section>;
}
