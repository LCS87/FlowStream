import { test, expect } from '@playwright/test'

function fakeJwt() {
  const header = btoa(JSON.stringify({ alg: 'HS256', typ: 'JWT' })).replace(/=/g, '').replace(/\+/g, '-').replace(/\//g, '_')
  const payload = btoa(JSON.stringify({
    sub: 'user-1',
    organization_id: 'org-demo',
    roles: ['ADMIN'],
    exp: Math.floor(Date.now() / 1000) + 3600
  })).replace(/=/g, '').replace(/\+/g, '-').replace(/\//g, '_')
  return `${header}.${payload}.signature`
}

test('login and navigate main flows', async ({ page }) => {
  await page.goto('/login')
  await expect(page.getByText('Entrar no FlowStream')).toBeVisible()
  await page.getByLabel('JWT').fill(fakeJwt())
  await page.getByRole('button', { name: 'Entrar' }).click()

  await expect(page.getByText('Dashboard')).toBeVisible()
  await page.getByRole('link', { name: 'Integrações' }).click()
  await expect(page.getByRole('heading', { name: 'Integrações' })).toBeVisible()

  await page.getByRole('link', { name: 'Lotes' }).click()
  await expect(page.getByRole('heading', { name: 'Lotes (CSV/JSON)' })).toBeVisible()

  await page.getByRole('link', { name: 'DLQ / Inconsistências' }).click()
  await expect(page.getByRole('heading', { name: 'DLQ / Inconsistências' })).toBeVisible()

  await page.getByRole('link', { name: 'Notificações' }).click()
  await expect(page.getByRole('heading', { name: 'Notificações' })).toBeVisible()
})
