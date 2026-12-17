import { expect, test } from '@playwright/test';
import { auth, jsonData, loginApi, loginUi, minimalPdf, uniqueSlug } from './helpers';

const enabled = Boolean(process.env.E2E_BASE_URL);

test.describe.serial('approval and publication flow', () => {
  test.skip(!enabled, 'Skipped: the disposable Docker-backed E2E stack is unavailable.');

  test('company to public QR/PDF with assignment, state checks, stale aliases, and mobile view', async ({ page, request }) => {
    const superSession = await loginApi(request, 'SUPER_ADMIN');
    const adminSession = await loginApi(request, 'ADMIN');
    const companyAdmin = await loginApi(request, 'COMPANY_ADMIN');
    const companyUser = await loginApi(request, 'COMPANY_USER');
    const suffix = uniqueSlug('e2e');
    const company = await jsonData<any>(await request.post('/api/admin/companies', {
      headers: auth(superSession.token),
      data: { name: `E2E ${suffix}`, slug: `e2e-company-${suffix}` },
    }));

    for (const [session, role] of [[companyAdmin, 'COMPANY_ADMIN'], [companyUser, 'COMPANY_USER']] as const) {
      expect((await request.post(
          `/api/companies/${company.id}/users/${session.userId}?role=${role}`,
          { headers: auth(superSession.token) })).status()).toBe(200);
    }

    const oldSlug = `e2e-restaurant-${suffix}`;
    const restaurant = await jsonData<any>(await request.post('/api/restaurants', {
      headers: auth(companyAdmin.token),
      data: { companyId: company.id, name: `E2E Restaurant ${suffix}`, slug: oldSlug, address: 'Test Street 21' },
    }));
    const approvals = await jsonData<any>(await request.get(
        '/api/admin/restaurants/approvals?page=0&size=100',
        { headers: auth(adminSession.token) }));
    const approval = approvals.items.find((item: any) => item.restaurantId === restaurant.id);
    expect(approval).toBeTruthy();

    await jsonData(await request.post(`/api/admin/restaurants/approvals/${approval.requestId}/approve`, {
      headers: auth(adminSession.token),
    }));
    await jsonData(await request.post(`/api/companies/${company.id}/restaurant-users`, {
      headers: auth(companyAdmin.token),
      data: {
        restaurantId: restaurant.id,
        userId: companyUser.userId,
        permissions: ['VIEW_RESTAURANT', 'VIEW_MENU', 'UPLOAD_MENU', 'VIEW_QR_CODE'],
      },
    }));

    const upload = await request.post('/api/menus/upload', {
      headers: auth(companyUser.token),
      multipart: {
        restaurantId: String(restaurant.id),
        language: 'tr',
        file: { name: 'menu.pdf', mimeType: 'application/pdf', buffer: minimalPdf('E2E Menu') },
      },
    });
    const menu = await jsonData<any>(upload);
    expect(menu.status).toBe('PENDING_APPROVAL');

    expect((await request.post(`/api/menus/${menu.id}/approve`, {
      headers: auth(companyUser.token),
    })).status()).toBe(403);
    await jsonData(await request.post(`/api/admin/pdf-approvals/${menu.id}/approve`, {
      headers: auth(adminSession.token),
    }));
    await jsonData(await request.post(`/api/menus/${menu.id}/publish`, {
      headers: auth(companyAdmin.token),
    }));

    const qr = await jsonData<any>(await request.get(`/api/restaurants/${restaurant.id}/qr`, {
      headers: auth(companyUser.token),
    }));
    expect(qr.content).toContain(oldSlug);
    expect(qr.data).toMatch(/^data:image\/png;base64,/);

    const publicInfo = await jsonData<any>(await request.get(`/api/public/menus/${oldSlug}`));
    expect(publicInfo.slug).toBe(oldSlug);
    const publicPdf = await request.get(`/api/public/menus/${oldSlug}/pdf?lang=tr`);
    expect(publicPdf.status()).toBe(200);
    expect(publicPdf.headers()['content-type']).toContain('application/pdf');
    expect((await publicPdf.body()).subarray(0, 4).toString()).toBe('%PDF');

    await page.setViewportSize({ width: 390, height: 844 });
    await page.goto(`/qr/menu/${oldSlug}`);
    await expect(page.getByRole('heading', { name: `E2E Restaurant ${suffix}` })).toBeVisible();
    const menuLink = page.getByRole('link', { name: /Open menu/ });
    await expect(menuLink).toBeVisible();
    const dimensions = await page.evaluate(() => ({
      width: document.documentElement.clientWidth,
      scrollWidth: document.documentElement.scrollWidth,
    }));
    expect(dimensions.scrollWidth).toBeLessThanOrEqual(dimensions.width + 1);
    expect((await menuLink.boundingBox())?.height).toBeGreaterThanOrEqual(44);

    const newSlug = `e2e-renamed-${suffix}`;
    const slugRequest = await jsonData<any>(await request.post(`/api/restaurants/${restaurant.id}/slug-change`, {
      headers: auth(companyAdmin.token),
      data: { requestedSlug: newSlug },
    }));
    await jsonData(await request.post(`/api/admin/slug-change-requests/${slugRequest.id}/approve`, {
      headers: auth(adminSession.token),
    }));
    const staleLanding = await request.get(`/api/public/menus/${oldSlug}`, { maxRedirects: 0 });
    expect(staleLanding.status()).toBe(301);
    expect(staleLanding.headers().location).toContain(newSlug);
    const stalePdf = await request.get(`/api/public/menus/${oldSlug}/pdf?lang=tr`, { maxRedirects: 0 });
    expect(stalePdf.status()).toBe(308);
    expect(stalePdf.headers().location).toContain(newSlug);

    await page.goto(`/qr/menu/${oldSlug}`);
    await expect(page.getByRole('heading', { name: `E2E Restaurant ${suffix}` })).toBeVisible();
    await expect(page).toHaveURL(new RegExp(`/qr/menu/${newSlug}$`));

    const replayPreview = await request.get(`/api/admin/pdf-approvals/${menu.id}/preview`, {
      headers: auth(adminSession.token),
    });
    expect(replayPreview.status()).toBe(200);
    await request.post('/api/auth/logout', { headers: auth(adminSession.token) });
    const stalePreview = await request.get(`/api/admin/pdf-approvals/${menu.id}/preview`, {
      headers: auth(adminSession.token),
    });
    expect(stalePreview.status()).toBe(401);
  });

  test('more than twenty restaurant approvals paginate in API and browser', async ({ page, request }) => {
    const superSession = await loginApi(request, 'SUPER_ADMIN');
    const companyAdminSession = await loginApi(request, 'COMPANY_ADMIN');
    const companyId = companyAdminSession.companies[0].id;
    const prefix = uniqueSlug('pagination');

    for (let index = 0; index < 21; index += 1) {
      expect((await request.post('/api/restaurants', {
        headers: auth(companyAdminSession.token),
        data: {
          companyId,
          name: `${prefix} ${index}`,
          slug: `${prefix}-${index}`,
        },
      })).status()).toBe(200);
    }

    await loginUi(page, 'ADMIN');
    const adminSession = await page.evaluate(() =>
      JSON.parse(sessionStorage.getItem('qr-menu-admin-auth') || '{}'));
    const first = await jsonData<any>(await request.get(
        '/api/admin/restaurants/approvals?page=0&size=20',
        { headers: auth(adminSession.token) }));
    const second = await jsonData<any>(await request.get(
        '/api/admin/restaurants/approvals?page=1&size=20',
        { headers: auth(superSession.token) }));
    expect(first.items).toHaveLength(20);
    expect(first.totalPages).toBeGreaterThanOrEqual(2);
    expect(second.items.length).toBeGreaterThan(0);

    await page.goto('/dashboard/approvals');
    const section = page.getByRole('heading', { name: 'Restaurant approvals' }).locator('..');
    await expect(section.getByText('1 /', { exact: false })).toBeVisible();
    const next = section.getByRole('button', { name: 'Next' });
    await expect(next).toBeEnabled();
    await next.click();
    await expect(section.getByText('2 /', { exact: false })).toBeVisible();
  });
});
