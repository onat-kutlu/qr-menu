import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { render, screen } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { getUsers, getAllCompanies } from '../lib/api-client';
import { useAuthStore } from '../lib/auth-store';
import { LocaleProvider } from '../lib/i18n';
import { UsersPage } from './UsersPage';

vi.mock('../lib/api-client', async (importOriginal) => ({
  ...(await importOriginal<typeof import('../lib/api-client')>()),
  getUsers: vi.fn(),
  getAllCompanies: vi.fn(),
}));

describe('UsersPage role capabilities', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(getUsers).mockResolvedValue({ items: [{ id: 2, email: 'worker@example.com', isActive: true, emailVerified: true, companies: [{ id: 1, name: 'Cafe Co', role: 'COMPANY_USER' }] }], page: 0, size: 20, totalElements: 1, totalPages: 1 });
    vi.mocked(getAllCompanies).mockResolvedValue([]);
  });

  it('keeps destructive and creation capabilities for super admins only', async () => {
    setRole('ADMIN');
    const { unmount } = renderPage();
    await screen.findByText('worker@example.com');
    expect(screen.queryByPlaceholderText('Temporary password')).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Deactivate' })).not.toBeInTheDocument();
    unmount();

    setRole('SUPER_ADMIN');
    renderPage();
    expect(await screen.findByPlaceholderText('Temporary password')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Deactivate' })).toBeInTheDocument();
  });
});

function setRole(highestRole: string) {
  useAuthStore.setState({ session: { token: 'jwt', userId: 1, email: `${highestRole}@example.com`, highestRole, companies: [], expiresIn: 100 } });
}

function renderPage() {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(<QueryClientProvider client={client}><LocaleProvider><UsersPage /></LocaleProvider></QueryClientProvider>);
}
