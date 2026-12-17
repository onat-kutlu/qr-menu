import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { getMyCompanies, getCompanyRestaurants, getRestaurantQr } from '../lib/api-client';
import { useAuthStore } from '../lib/auth-store';
import { LocaleProvider } from '../lib/i18n';
import { CompanyQrPage } from './CompanyQrPage';

vi.mock('../lib/api-client', async (importOriginal) => ({
  ...(await importOriginal<typeof import('../lib/api-client')>()),
  getMyCompanies: vi.fn(),
  getCompanyRestaurants: vi.fn(),
  getRestaurantQr: vi.fn(),
}));

describe('CompanyQrPage', () => {
  beforeEach(() => {
    localStorage.clear();
    vi.clearAllMocks();
    useAuthStore.setState({ session: { token: 'jwt', userId: 1, email: 'owner@example.com', highestRole: 'COMPANY_ADMIN', companies: [{ id: 1, name: 'One', role: 'COMPANY_ADMIN' }, { id: 2, name: 'Two', role: 'COMPANY_ADMIN' }], expiresIn: 100 } });
    vi.mocked(getMyCompanies).mockResolvedValue([{ id: 1, name: 'One', slug: 'one', status: 'ACTIVE' }, { id: 2, name: 'Two', slug: 'two', status: 'ACTIVE' }]);
    vi.mocked(getCompanyRestaurants).mockImplementation(async (companyId) => [{ id: companyId === 1 ? 11 : 22, companyId, name: companyId === 1 ? 'Cafe One' : 'Cafe Two', slug: companyId === 1 ? 'one' : 'two', status: 'ACTIVE', monthlyUploadQuota: 10, monthlyUploadsUsed: 0 }]);
    vi.mocked(getRestaurantQr).mockImplementation(async (id) => ({ format: 'png', content: `/qr/menu/${id}`, data: `qr-${id}` }));
  });

  it('clears a stale QR when company context changes', async () => {
    const user = userEvent.setup();
    const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    render(<QueryClientProvider client={client}><LocaleProvider><CompanyQrPage /></LocaleProvider></QueryClientProvider>);
    await user.click(await screen.findByRole('button', { name: 'Generate' }));
    expect(await screen.findByAltText('Restaurant QR code')).toHaveAttribute('src', 'qr-11');
    expect(screen.getByLabelText('Company')).toHaveClass('field-control');
    expect(screen.getByLabelText('Restaurants')).toHaveClass('field-control');
    expect(screen.getAllByRole('button', { name: 'What is a slug?' })).not.toHaveLength(0);
    expect(screen.getByAltText('Restaurant QR code')).toHaveClass('max-w-64');

    await user.selectOptions(screen.getByLabelText('Company'), '2');
    await waitFor(() => expect(screen.queryByAltText('Restaurant QR code')).not.toBeInTheDocument());
  });
});
