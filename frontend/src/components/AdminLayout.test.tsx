import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { AdminLayout } from './AdminLayout';
import { useAuthStore } from '../lib/auth-store';
import { logout } from '../lib/api-client';
import { LocaleProvider } from '../lib/i18n';

vi.mock('../lib/api-client', () => ({ logout: vi.fn() }));

describe('AdminLayout logout', () => {
  beforeEach(() => {
    sessionStorage.clear();
    vi.clearAllMocks();
    useAuthStore.setState({
      session: {
        token: 'jwt',
        userId: 1,
        email: 'admin@example.com',
        highestRole: 'ADMIN',
        companies: [],
        expiresIn: 1000,
      },
    });
  });

  it('calls the server and clears local state after successful logout', async () => {
    vi.mocked(logout).mockResolvedValue(undefined);
    const user = userEvent.setup();
    renderLayout();

    await user.click(screen.getByRole('button', { name: /log out/i }));

    await waitFor(() => expect(screen.getByText('login')).toBeInTheDocument());
    expect(logout).toHaveBeenCalledOnce();
    expect(useAuthStore.getState().session).toBeNull();
    expect(sessionStorage.getItem('qr-menu-admin-auth')).toBeNull();
  });

  it('keeps the version footer in the layout flow below page content', () => {
    renderLayout();
    const footer = screen.getByRole('contentinfo');
    expect(footer).toHaveTextContent('v0.0.1');
    expect(footer).not.toHaveClass('fixed', 'absolute');
  });

  it('clears local state even when server logout fails', async () => {
    vi.mocked(logout).mockRejectedValue(new Error('network unavailable'));
    const user = userEvent.setup();
    renderLayout();

    await user.click(screen.getByRole('button', { name: /log out/i }));

    await waitFor(() => expect(screen.getByText('login')).toBeInTheDocument());
    expect(logout).toHaveBeenCalledOnce();
    expect(useAuthStore.getState().session).toBeNull();
  });
});

function renderLayout() {
  render(
    <LocaleProvider>
      <MemoryRouter initialEntries={['/dashboard']} future={{ v7_startTransition: true, v7_relativeSplatPath: true }}>
        <Routes>
          <Route path="/login" element={<p>login</p>} />
          <Route element={<AdminLayout />}>
            <Route path="/dashboard" element={<p>dashboard</p>} />
          </Route>
        </Routes>
      </MemoryRouter>
    </LocaleProvider>,
  );
}
