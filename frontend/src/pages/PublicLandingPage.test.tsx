import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { act, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { canonicalPublicPath, menuOpenUrl, PublicLandingPage } from './PublicLandingPage';
import { LocaleProvider } from '../lib/i18n';
import { getPublicRestaurant } from '../lib/api-client';

vi.mock('../lib/api-client', () => ({
  getApiErrorMessage: () => 'error',
  getPublicRestaurant: vi.fn(),
}));

const restaurant = {
    id: 1,
    name: 'Sunset Cafe',
    slug: 'sunset-cafe',
    address: 'Uzun bir İstanbul adresi, Kadikoy',
    phone: '+90 555 123 45 67',
    languages: ['tr', 'en'],
    openUrls: {
      tr: '/api/public/menus/sunset-cafe/pdf?lang=tr',
      en: '/api/public/menus/sunset-cafe/pdf?lang=en',
    },
    status: 'ACTIVE',
};

describe('PublicLandingPage', () => {
  beforeEach(() => {
    localStorage.clear();
    window.history.replaceState(null, '', '/qr/menu/sunset-cafe');
    vi.clearAllMocks();
    vi.mocked(getPublicRestaurant).mockResolvedValue(restaurant);
  });

  it('uses backend open URLs once and exposes accessible contact targets', async () => {
    renderPage();

    expect(await screen.findByRole('img', { name: 'Sunset Cafe logo' })).toHaveTextContent('SC');
    const turkish = screen.getByRole('link', { name: 'Open menu in Turkish' });
    const english = screen.getByRole('link', { name: 'Open menu in English' });
    expect(turkish).toHaveAttribute('href', expect.stringContaining('/api/public/menus/sunset-cafe/pdf?lang=tr&visitId='));
    expect(english).not.toHaveAttribute('target');
    expect(screen.getByRole('link', { name: /\+90 555/ })).toHaveAttribute('href', 'tel:+905551234567');
    expect(getPublicRestaurant).toHaveBeenCalledTimes(1);
  });

  it.each([320, 375, 390, 430, 768])('renders the responsive card at %ipx without page overflow', async (width) => {
    act(() => {
      Object.defineProperty(window, 'innerWidth', { configurable: true, value: width });
      window.dispatchEvent(new Event('resize'));
    });
    renderPage();

    const main = (await screen.findByRole('heading', { name: 'Sunset Cafe' })).closest('main');
    expect(main).toHaveClass('overflow-x-clip');
    expect(document.documentElement.scrollWidth).toBeLessThanOrEqual(width);
    expect(screen.getByRole('contentinfo')).toHaveTextContent('v0.0.1');
  });

  it('replaces a legacy slug with the server canonical public URL', async () => {
    vi.mocked(getPublicRestaurant).mockResolvedValue({ ...restaurant, redirectUrl: '/api/public/menus/sunset-cafe' });
    window.history.replaceState(null, '', '/qr/menu/old-sunset-cafe');
    renderPage('old-sunset-cafe');

    await screen.findByRole('heading', { name: 'Sunset Cafe' });
    await waitFor(() => expect(window.location.pathname).toBe('/qr/menu/sunset-cafe'));
  });

  it('shows a labeled skeleton, then a retryable error state', async () => {
    let rejectRequest: (reason: Error) => void = () => undefined;
    vi.mocked(getPublicRestaurant)
      .mockImplementationOnce(() => new Promise((_resolve, reject) => { rejectRequest = reject; }))
      .mockResolvedValueOnce(restaurant);

    renderPage();
    expect(screen.getByRole('status', { name: 'Loading menu' })).toHaveAttribute('aria-label', 'Loading menu');
    await act(async () => rejectRequest(new Error('offline')));
    expect(await screen.findByRole('alert')).toHaveTextContent('error');
    await userEvent.setup().click(screen.getByRole('button', { name: 'Try again' }));
    expect(await screen.findByRole('heading', { name: 'Sunset Cafe' })).toBeInTheDocument();
  });

  it('shows an accessible empty state when the restaurant has no live menu', async () => {
    vi.mocked(getPublicRestaurant).mockResolvedValue({ ...restaurant, languages: [], openUrls: {} });
    renderPage();
    expect(await screen.findByText('No published menu is available for this restaurant yet.').then((element) => element.closest('[role="status"]'))).toHaveTextContent('No published menu is available');
  });

  it('syncs html language and explicitly changes locale', async () => {
    const user = userEvent.setup();
    renderPage();
    await screen.findByRole('heading', { name: 'Sunset Cafe' });

    await user.click(screen.getByRole('button', { name: 'Change language: TR' }));
    expect(document.documentElement).toHaveAttribute('lang', 'tr');
  });
});

describe('public URL contract helpers', () => {
  it('builds canonical public paths from API redirect URLs', () => {
    expect(canonicalPublicPath('https://menu.test/api/public/menus/new-slug', 'new-slug', 'old-slug')).toBe('/qr/menu/new-slug');
  });

  it('adds visitId without changing the backend open contract or duplicating parameters', () => {
    expect(menuOpenUrl('/api/public/menus/cafe/pdf?lang=tr&visitId=old', 'new-visit')).toBe('/api/public/menus/cafe/pdf?lang=tr&visitId=new-visit');
  });
});

function renderPage(slug = 'sunset-cafe') {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(<LocaleProvider><QueryClientProvider client={client}><MemoryRouter initialEntries={[`/qr/menu/${slug}`]} future={{ v7_startTransition: true, v7_relativeSplatPath: true }}><Routes><Route path="/qr/menu/:slug" element={<PublicLandingPage />} /></Routes></MemoryRouter></QueryClientProvider></LocaleProvider>);
}
