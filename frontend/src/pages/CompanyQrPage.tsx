import { useEffect, useState } from 'react';
import { useMutation } from '@tanstack/react-query';
import { getApiErrorMessage, getRestaurantQr } from '../lib/api-client';
import { useLocale } from '../lib/i18n';
import { useCompanyWorkspace } from '../lib/use-company-workspace';
import { toast } from 'sonner';
import { SlugDisplay, SlugHelp } from '../components/SlugHelp';

export function CompanyQrPage() {
  const { t } = useLocale();
  const workspace = useCompanyWorkspace();
  const [selectedRestaurantId, setSelectedRestaurantId] = useState<number>();
  const restaurantId = workspace.restaurants.some((restaurant) => restaurant.id === selectedRestaurantId)
    ? selectedRestaurantId
    : workspace.restaurants[0]?.id;
  const selectedRestaurant = workspace.restaurants.find((restaurant) => restaurant.id === restaurantId);
  const query = useMutation({ mutationFn: () => getRestaurantQr(restaurantId as number), onError: (error) => toast.error(getApiErrorMessage(error, t('common.error'))) });
  useEffect(() => { query.reset(); }, [restaurantId, workspace.selectedCompanyId]); // The displayed code must belong to the current selection.

  return <section className="space-y-6"><div><h1 className="text-3xl font-semibold">{t('company.qr')}</h1><p className="mt-2 text-slate-400">{t('company.qrDescription')}</p></div><div className="glass-card w-full max-w-md rounded-2xl border border-slate-700/70 p-4 sm:p-5"><div className="space-y-3"><label className="block"><span className="field-label">{t('company.company')}</span><select aria-label={t('company.company')} value={workspace.selectedCompanyId || ''} onChange={(event) => { workspace.setSelectedCompanyId(Number(event.target.value)); setSelectedRestaurantId(undefined); }} className="field-control mt-1.5 text-sm"><option value="">{t('company.selectCompany')}</option>{workspace.companies.map((company) => <option key={company.id} value={company.id}>{company.name}</option>)}</select></label><label className="block"><span className="field-label">{t('company.restaurants')}</span><select required value={restaurantId || ''} onChange={(event) => setSelectedRestaurantId(Number(event.target.value))} className="field-control mt-1.5 text-sm" disabled={!workspace.restaurants.length}><option value="">{workspace.restaurants.length ? t('company.selectRestaurant') : t('company.noRestaurants')}</option>{workspace.restaurants.map((restaurant) => <option key={restaurant.id} value={restaurant.id}>{restaurant.name}</option>)}</select></label>{selectedRestaurant && <div><span className="field-label inline-flex items-center gap-1.5">{t('restaurants.columns.slug')} <SlugHelp /></span><div className="mt-1 text-sm"><SlugDisplay value={selectedRestaurant.slug} /></div></div>}<button disabled={!restaurantId || query.isPending} onClick={() => query.mutate()} className="w-full rounded bg-cyan-400 px-3 py-2.5 text-sm font-semibold text-slate-950 disabled:opacity-50">{t('company.generate')}</button></div>{query.data && <div className="mt-5 text-center"><img src={query.data.data} alt={t('company.qrAlt')} className="mx-auto aspect-square h-auto w-full max-w-64 rounded bg-white p-3" /><p className="mt-3 flex items-start justify-center gap-1 overflow-wrap-anywhere text-xs text-slate-500"><span className="min-w-0 break-all">{query.data.content}</span><SlugHelp /></p></div>}</div></section>;
}
