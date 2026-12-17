import { useEffect, useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { getCompanyRestaurants, getMyCompanies } from './api-client';
import { useAuthStore } from './auth-store';

export function useCompanyWorkspace() {
  const session = useAuthStore((state) => state.session);
  const companiesQuery = useQuery({ queryKey: ['my-companies'], queryFn: getMyCompanies });
  const companies = companiesQuery.data || [];
  const membershipCompanies = session?.companies || [];
  const storageKey = `qr-menu-selected-company:${session?.userId ?? 'anonymous'}`;
  const [selectedCompanyId, setSelectedCompanyIdState] = useState<number | undefined>(() => {
    const stored = localStorage.getItem(storageKey);
    if (stored && Number.isFinite(Number(stored))) return Number(stored);
    return membershipCompanies[0]?.id;
  });
  const setSelectedCompanyId = (companyId: number) => {
    localStorage.setItem(storageKey, String(companyId));
    setSelectedCompanyIdState(companyId);
  };

  useEffect(() => {
    if (companies.length > 0 && !companies.some((company) => company.id === selectedCompanyId)) {
      const next = companies[0].id;
      localStorage.setItem(storageKey, String(next));
      setSelectedCompanyIdState(next);
    }
  }, [companies, selectedCompanyId, storageKey]);

  const restaurantsQuery = useQuery({
    queryKey: ['my-company-restaurants', selectedCompanyId],
    queryFn: () => getCompanyRestaurants(selectedCompanyId as number),
    enabled: Boolean(selectedCompanyId),
  });
  const selectedMembership = membershipCompanies.find((company) => company.id === selectedCompanyId);
  const canManageCompany = selectedMembership?.role === 'COMPANY_ADMIN';

  return {
    companies,
    companiesQuery,
    selectedCompanyId,
    setSelectedCompanyId,
    selectedMembership,
    restaurants: restaurantsQuery.data || [],
    restaurantsQuery,
    canManageCompany,
  };
}