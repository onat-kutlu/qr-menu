import { afterEach, describe, expect, it, vi } from 'vitest';
import { apiClient, getAllCompanies } from './api-client';

describe('api-client pagination', () => {
  afterEach(() => vi.restoreAllMocks());

  it('loads every company page so memberships beyond the first twenty are available', async () => {
    const first = Array.from({ length: 20 }, (_, index) => ({ id: index + 1, name: `Company ${index + 1}`, slug: `company-${index + 1}`, status: 'ACTIVE' }));
    const twentyFirst = { id: 21, name: 'Company 21', slug: 'company-21', status: 'ACTIVE' };
    vi.spyOn(apiClient, 'get')
      .mockResolvedValueOnce({ data: { data: { items: first, page: 0, size: 20, totalElements: 21, totalPages: 2 } } } as never)
      .mockResolvedValueOnce({ data: { data: { items: [twentyFirst], page: 1, size: 20, totalElements: 21, totalPages: 2 } } } as never);

    await expect(getAllCompanies()).resolves.toHaveLength(21);
    expect(apiClient.get).toHaveBeenCalledTimes(2);
  });
});
