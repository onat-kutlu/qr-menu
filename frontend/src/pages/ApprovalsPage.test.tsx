import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { LocaleProvider } from '../lib/i18n';
import { ApprovalsPage } from './ApprovalsPage';
import { approveRestaurant, getMenuApprovals, getRestaurantApprovals, previewMenu } from '../lib/api-client';

vi.mock('../lib/api-client', async (importOriginal) => {
  const actual = await importOriginal<typeof import('../lib/api-client')>();
  return {
    ...actual,
    getMenuApprovals: vi.fn().mockResolvedValue(page([])),
    getRestaurantApprovals: vi.fn(),
    getSlugChanges: vi.fn().mockResolvedValue(page([])),
    approveMenu: vi.fn(),
    publishMenu: vi.fn(),
    previewMenu: vi.fn(),
    rejectMenu: vi.fn(),
    approveRestaurant: vi.fn(),
    rejectRestaurant: vi.fn(),
    approveSlugChange: vi.fn(),
  };
});

function page<T>(items: T[], current = 0, totalPages = 1) {
  return { items, page: current, size: 20, totalElements: items.length, totalPages };
}

function renderPage() {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(<QueryClientProvider client={client}><LocaleProvider><ApprovalsPage /></LocaleProvider></QueryClientProvider>);
}

describe('ApprovalsPage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(getMenuApprovals).mockResolvedValue(page([]));
    vi.mocked(getRestaurantApprovals).mockImplementation(async (current) => page(current === 0 ? [{ requestId: 77, restaurantId: 12, restaurant: { id: 12, companyId: 1, name: 'Cafe', slug: 'cafe', status: 'PENDING_APPROVAL', monthlyUploadQuota: 10, monthlyUploadsUsed: 0 } }] : [], current, 2));
  });

  it('uses the distinct approval request id', async () => {
    vi.mocked(approveRestaurant).mockResolvedValue({} as never);
    const user = userEvent.setup();
    renderPage();
    await user.click(await screen.findByRole('button', { name: 'Approve' }));
    expect(approveRestaurant).toHaveBeenCalledWith(77);
  });

  it('paginates restaurant approvals independently', async () => {
    const user = userEvent.setup();
    renderPage();
    expect(await screen.findByText('cafe')).toBeInTheDocument();
    const next = screen.getAllByRole('button', { name: 'Next page' })[1];
    await user.click(next);
    await waitFor(() => expect(getRestaurantApprovals).toHaveBeenLastCalledWith(1));
  });

  it('shows previews in an in-app iframe and releases the object URL', async () => {
    vi.mocked(previewMenu).mockResolvedValue('blob:preview');
    vi.mocked(getMenuApprovals).mockResolvedValue(page([{ id: 9, restaurantId: 3, language: 'en', status: 'PENDING_APPROVAL', versionNumber: 1 }]));
    const revoke = vi.fn();
    Object.defineProperty(URL, 'revokeObjectURL', { configurable: true, value: revoke });
    const user = userEvent.setup();
    vi.mocked(getRestaurantApprovals).mockResolvedValue(page([]));
    renderPage();
    await user.click(await screen.findByRole('button', { name: 'Preview' }));
    expect(await screen.findByTitle('menu-9')).toHaveAttribute('src', 'blob:preview');
    await user.click(screen.getByRole('button', { name: 'Close' }));
    await waitFor(() => expect(revoke).toHaveBeenCalledWith('blob:preview'));
  });

  it('renders API errors for approval queues', async () => {
    vi.mocked(getRestaurantApprovals).mockRejectedValue({ response: { data: { message: 'Approvals unavailable' } } });
    renderPage();
    expect(await screen.findByText('Approvals unavailable')).toBeInTheDocument();
  });
});
