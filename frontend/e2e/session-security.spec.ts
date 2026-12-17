import { expect, test } from '@playwright/test';
import { auth, loginApi } from './helpers';

const enabled = Boolean(process.env.E2E_BASE_URL);

test.describe('session replay protection', () => {
  test.skip(!enabled, 'Skipped: the Docker-backed E2E API is unavailable.');

  test('logout revokes refresh and protected replay for the same JWT', async ({ request }) => {
    const session = await loginApi(request, 'ADMIN');
    expect((await request.get('/api/admin/dashboard', {
      headers: auth(session.token),
    })).status()).toBe(200);

    expect((await request.post('/api/auth/logout', {
      headers: auth(session.token),
    })).status()).toBe(200);
    expect((await request.get('/api/admin/dashboard', {
      headers: auth(session.token),
    })).status()).toBe(401);
    expect((await request.post('/api/auth/refresh', {
      headers: auth(session.token),
    })).status()).toBe(401);
  });
});
