import { expect, test } from '@playwright/test';
import { auth, browserSession, loginUi, roles, type Role } from './helpers';

const enabled = Boolean(process.env.E2E_BASE_URL);

test.describe('four-role browser capability matrix', () => {
  test.skip(!enabled, 'Skipped: set E2E_BASE_URL and run a disposable Docker Compose stack.');

  for (const role of Object.keys(roles) as Role[]) {
    test(`${role} login, navigation, route guard, and capability`, async ({ page, request }) => {
      await loginUi(page, role);

      if (role === 'SUPER_ADMIN' || role === 'ADMIN') {
        await expect(page).toHaveURL(/\/dashboard$/);
        await expect(page.getByRole('link', { name: 'Approvals' })).toBeVisible();
        await expect(page.getByRole('link', { name: 'My company' })).toHaveCount(0);

        const session = await browserSession(page);
        const create = await request.post('/api/admin/companies', {
          headers: auth(session.token),
          data: { name: `Capability ${role}`, slug: `capability-${role.toLowerCase()}-${Date.now()}` },
        });
        expect(create.status()).toBe(role === 'SUPER_ADMIN' ? 200 : 403);
      } else {
        await expect(page).toHaveURL(/\/dashboard\/company$/);
        await expect(page.getByRole('link', { name: 'My company' })).toBeVisible();
        await expect(page.getByRole('link', { name: 'Approvals' })).toHaveCount(0);

        await page.getByRole('link', { name: 'Employees' }).click();
        const addEmployee = page.getByRole('button', { name: 'Add employee' });
        if (role === 'COMPANY_ADMIN') {
          await expect(addEmployee).toBeVisible();
        } else {
          await expect(addEmployee).toHaveCount(0);
        }

        await page.goto('/dashboard/approvals');
        await expect(page).toHaveURL(/\/dashboard\/company$/);
      }
    });
  }
});
