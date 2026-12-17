import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { getRestaurants, updateRestaurant } from '../lib/api-client';
import { LocaleProvider } from '../lib/i18n';
import { RestaurantsPage } from './RestaurantsPage';

vi.mock('../lib/api-client', async (importOriginal) => ({
  ...(await importOriginal<typeof import('../lib/api-client')>()),
  getRestaurants: vi.fn(),
  updateRestaurant: vi.fn(),
}));

describe('RestaurantsPage drafts', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(getRestaurants).mockResolvedValue({ items: [{ id: 4, companyId: 1, name: 'Draft Cafe', slug: 'draft-cafe', status: 'ACTIVE', monthlyUploadQuota: 10, monthlyUploadsUsed: 3 }], page: 0, size: 20, totalElements: 1, totalPages: 1 });
    vi.spyOn(window, 'confirm').mockReturnValue(true);
  });

  it('does not mutate until save is explicitly confirmed and supports cancel', async () => {
    vi.mocked(updateRestaurant).mockResolvedValue({} as never);
    const user = userEvent.setup();
    const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    render(<QueryClientProvider client={client}><LocaleProvider><RestaurantsPage /></LocaleProvider></QueryClientProvider>);
    const quota = await screen.findByLabelText('Draft Cafe Quota');
    await user.clear(quota);
    await user.type(quota, '12');
    expect(updateRestaurant).not.toHaveBeenCalled();
    await user.click(screen.getByRole('button', { name: 'Cancel' }));
    expect(quota).toHaveValue(10);
    await user.clear(quota);
    await user.type(quota, '15');
    await user.click(screen.getByRole('button', { name: 'Save' }));
    expect(window.confirm).toHaveBeenCalled();
    expect(updateRestaurant).toHaveBeenCalledWith(4, { status: 'ACTIVE', monthlyUploadQuota: 15 });
  });
});
