import { test, expect } from '@playwright/test';

// This test simulates a 401 response for the focus list API and
// asserts that the app logs out the user and navigates to /login.

test('401 triggers logout and redirect to login', async ({ page }) => {
  // Intercept focus API and always return 401
  await page.route('**/focus/api/v1/focus-blocks**', route => {
    route.fulfill({
      status: 401,
      contentType: 'application/json',
      body: JSON.stringify({ message: 'Unauthorized' })
    });
  });

  // Optionally pre-set a token to emulate logged-in state
  await page.addInitScript(() => {
    try { localStorage.setItem('access_token', 'dev-temporary-token'); } catch(e){}
  });

  // Go to the app root (make sure dev server is running on :4200)
  await page.goto('/');

  // Give the app a moment to make the request and handle the 401
  await page.waitForTimeout(1000);

  // Expect the app to navigate to /login
  await expect(page).toHaveURL(/\/login/);
});
