import type { ReactNode } from 'react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { act, renderHook, waitFor } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { getMyCompanies } from './api-client';
import { useAuthStore } from './auth-store';
import { useCompanyWorkspace } from './use-company-workspace';

vi.mock('./api-client', async (importOriginal) => ({
  ...(await importOriginal<typeof import('./api-client')>()),
  getMyCompanies: vi.fn(),
  getCompanyRestaurants: vi.fn().mockResolvedValue([]),
}));

describe('useCompanyWorkspace', () => {
  beforeEach(() => {
    localStorage.clear();
    const companies = Array.from({ length: 25 }, (_, index) => ({ id: index + 1, name: `Company ${index + 1}`, role: index === 24 ? 'COMPANY_ADMIN' : 'COMPANY_USER' }));
    useAuthStore.setState({ session: { token: 'jwt', userId: 8, email: 'user@example.com', highestRole: 'COMPANY_ADMIN', companies, expiresIn: 100 } });
    vi.mocked(getMyCompanies).mockResolvedValue(companies.map(({ id, name }) => ({ id, name, slug: `company-${id}`, status: 'ACTIVE' })));
  });

  it('persists multi-company context across remounts and reloads', async () => {
    const first = renderWorkspaceHook();
    await waitFor(() => expect(first.result.current.companies).toHaveLength(25));
    act(() => first.result.current.setSelectedCompanyId(25));
    expect(first.result.current.selectedMembership?.role).toBe('COMPANY_ADMIN');
    first.unmount();

    const second = renderWorkspaceHook();
    expect(second.result.current.selectedCompanyId).toBe(25);
    await waitFor(() => expect(second.result.current.selectedMembership?.role).toBe('COMPANY_ADMIN'));
  });
});

function renderWorkspaceHook() {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return renderHook(() => useCompanyWorkspace(), { wrapper: ({ children }: { children: ReactNode }) => <QueryClientProvider client={client}>{children}</QueryClientProvider> });
}
