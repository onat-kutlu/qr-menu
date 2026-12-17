import { expect, type APIRequestContext, type Page } from '@playwright/test';

export const roles = {
  SUPER_ADMIN: { email: 'SUPER_ADMIN@xyz.com', password: 'SUPER_ADMIN' },
  ADMIN: { email: 'ADMIN@xyz.com', password: 'ADMIN' },
  COMPANY_ADMIN: { email: 'COMPANY_ADMIN@xyz.com', password: 'COMPANY_ADMIN' },
  COMPANY_USER: { email: 'COMPANY_USER@xyz.com', password: 'COMPANY_USER' },
} as const;

export type Role = keyof typeof roles;
export type LoginSession = { token: string; userId: number; highestRole: string; companies: Array<{ id: number; name: string; role: string }> };

export function auth(token: string) {
  return { Authorization: `Bearer ${token}` };
}

export async function loginApi(request: APIRequestContext, role: Role) {
  const response = await request.post('/api/auth/login', { data: roles[role] });
  expect(response.status()).toBe(200);
  const body = await response.json();
  return body.data as LoginSession;
}

export async function loginUi(page: Page, role: Role) {
  await page.goto('/login');
  await page.getByLabel('Email').fill(roles[role].email);
  await page.getByLabel('Password').fill(roles[role].password);
  await page.getByRole('button', { name: 'Sign in' }).click();
  await expect(page).not.toHaveURL(/\/login$/);
}

export async function browserSession(page: Page): Promise<LoginSession> {
  return page.evaluate(() => JSON.parse(sessionStorage.getItem('qr-menu-admin-auth') || '{}'));
}

export async function jsonData<T>(response: { status(): number; json(): Promise<any> }, expected = 200): Promise<T> {
  expect(response.status()).toBe(expected);
  return (await response.json()).data as T;
}

export function uniqueSlug(prefix: string) {
  return `${prefix}-${Date.now()}-${Math.floor(Math.random() * 100_000)}`;
}

export function minimalPdf(label: string) {
  const content = `BT /F1 12 Tf 30 260 Td (${label}) Tj ET\n`;
  const objects = [
    '<< /Type /Catalog /Pages 2 0 R >>',
    '<< /Type /Pages /Kids [3 0 R] /Count 1 >>',
    '<< /Type /Page /Parent 2 0 R /MediaBox [0 0 300 300] /Contents 4 0 R >>',
    `<< /Length ${Buffer.byteLength(content)} >>\nstream\n${content}endstream`,
    '<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>',
  ];
  let pdf = '%PDF-1.4\n';
  const offsets = [0];
  objects.forEach((object, index) => {
    offsets.push(Buffer.byteLength(pdf));
    pdf += `${index + 1} 0 obj\n${object}\nendobj\n`;
  });
  const xref = Buffer.byteLength(pdf);
  pdf += `xref\n0 ${objects.length + 1}\n0000000000 65535 f \n`;
  offsets.slice(1).forEach((offset) => {
    pdf += `${String(offset).padStart(10, '0')} 00000 n \n`;
  });
  pdf += `trailer\n<< /Size ${objects.length + 1} /Root 1 0 R >>\nstartxref\n${xref}\n%%EOF\n`;
  return Buffer.from(pdf);
}
