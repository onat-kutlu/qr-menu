import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { assignRestaurantUser, getCompanyUsers, getRestaurantAssignments, getRestaurantPermissions } from '../lib/api-client';
import { LocaleProvider } from '../lib/i18n';
import { CompanyUsersPage } from './CompanyUsersPage';

vi.mock('../lib/api-client', async (importOriginal) => ({
  ...(await importOriginal<typeof import('../lib/api-client')>()),
  getCompanyUsers: vi.fn(),
  getRestaurantAssignments: vi.fn(),
  getRestaurantPermissions: vi.fn(),
  assignRestaurantUser: vi.fn(),
  updateRestaurantAssignment: vi.fn(),
  deactivateRestaurantAssignment: vi.fn(),
  createCompanyUser: vi.fn(),
}));
vi.mock('../lib/use-company-workspace', () => ({
  useCompanyWorkspace: () => ({
    selectedCompanyId: 5,
    setSelectedCompanyId: vi.fn(),
    companies: [{ id: 5, name: 'Cafe Group', slug: 'cafe-group', status: 'ACTIVE' }],
    restaurants: [{ id: 9, companyId: 5, name: 'Harbor Cafe', slug: 'harbor', status: 'ACTIVE', monthlyUploadQuota: 10, monthlyUploadsUsed: 0 }],
    canManageCompany: true,
  }),
}));

describe('Company restaurant assignments', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(getCompanyUsers).mockResolvedValue([{ id: 12, email: 'staff@example.com', isActive: true, emailVerified: true, companies: [{ id: 5, name: 'Cafe Group', role: 'COMPANY_USER' }] }]);
    vi.mocked(getRestaurantAssignments).mockResolvedValue([]);
    vi.mocked(getRestaurantPermissions).mockResolvedValue(['VIEW_RESTAURANT', 'UPLOAD_MENU']);
    vi.mocked(assignRestaurantUser).mockResolvedValue({} as never);
  });

  it('assigns a company user to a restaurant with selected permissions', async () => {
    const user = userEvent.setup();
    const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    render(<QueryClientProvider client={client}><LocaleProvider><CompanyUsersPage /></LocaleProvider></QueryClientProvider>);
    await screen.findAllByText('staff@example.com');
    await user.selectOptions(screen.getByLabelText('User'), '12');
    await user.selectOptions(screen.getByLabelText('Restaurants'), '9');
    await user.click(screen.getByLabelText('UPLOAD_MENU'));
    await user.click(screen.getByRole('button', { name: 'Assign' }));
    expect(assignRestaurantUser).toHaveBeenCalledWith(5, { restaurantId: 9, userId: 12, permissions: ['UPLOAD_MENU'] });
  });
});
