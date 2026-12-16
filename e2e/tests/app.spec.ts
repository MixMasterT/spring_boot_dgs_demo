import { expect, test, type Page } from '@playwright/test';

/**
 * The app as a person uses it, in a real browser: sign in, pick a profile, and check
 * that the server-built screens and parental controls behave end to end.
 * Uses the demo seed data (see the README's demo logins).
 */

async function signIn(page: Page, email: string, password: string) {
  await page.goto('/');
  await page.getByRole('link', { name: 'Sign in' }).click();
  await page.getByLabel('Email').fill(email);
  await page.getByLabel('Password').fill(password);
  await page.getByRole('button', { name: 'Sign in' }).click();
}

async function pickProfile(page: Page, name: string, pin?: string) {
  await expect(page.getByRole('heading', { name: "Who's watching?" })).toBeVisible();
  await page.getByRole('button', { name: new RegExp(`^${name}`) }).click();
  if (pin) {
    await page.getByLabel(`PIN for ${name}`).fill(pin);
    await page.getByRole('button', { name: 'Continue' }).click();
  }
  await expect(page.getByRole('heading', { name: `Hi, ${name}` })).toBeVisible();
}

async function switchProfile(page: Page, name: string, pin?: string) {
  await page.getByTitle('Switch profile').click();
  await pickProfile(page, name, pin);
}

test('a wrong password shows an error on the sign-in page', async ({ page }) => {
  await signIn(page, 'rivera@example.com', 'not-the-password');

  await expect(page.getByText('Wrong email or password.')).toBeVisible();
});

test('a child gets a personal home screen with no parental controls', async ({ page }) => {
  await signIn(page, 'rivera@example.com', 'rivera-demo');
  await pickProfile(page, 'Leo');

  await expect(page.getByText('Picked for Leo')).toBeVisible();
  await expect(page.getByText('Parental controls')).toHaveCount(0);

  // Leo's limit is TV-Y7: every rating badge on his screen is TV-Y or TV-Y7.
  // (Checks the limit, not hidden shows: those change whenever a parent uses the
  // controls, and the next test covers hiding with data it sets up itself.)
  const badges = await page.locator('.badge').allTextContents();
  expect(badges.length).toBeGreaterThan(0);
  for (const badge of badges) {
    expect(['TV-Y', 'TV-Y7']).toContain(badge.trim());
  }
  await expect(page.getByText('Stranger Things')).toHaveCount(0); // TV-14
});

test("a parent hides a show and it disappears from the child's screen", async ({ page }) => {
  await signIn(page, 'rivera@example.com', 'rivera-demo');
  await pickProfile(page, 'Maria', '1111');

  const leosShows = page.locator('.control').filter({ hasText: 'Shows Leo can see' });
  const bluey = leosShows.getByRole('checkbox', { name: /Bluey/ });

  // These checkboxes are controlled by the server: a click sends the mutation, refetches
  // the screen, and only then shows the new state. So: click, then let expect() wait for
  // the round-trip (it retries until it passes). Playwright's check()/uncheck() would
  // instead verify the state immediately after the click, before the server has answered.

  // Start from the seed state, in case an earlier failed run left Bluey hidden.
  if (!(await bluey.isChecked())) {
    await bluey.click();
    await expect(bluey).toBeChecked();
  }

  // Parent: hide Bluey for Leo.
  await bluey.click();
  await expect(bluey).not.toBeChecked();

  // Child: Bluey is gone.
  await switchProfile(page, 'Leo');
  await expect(page.getByText('Bluey')).toHaveCount(0);

  // Put the data back for the next run.
  await switchProfile(page, 'Maria', '1111');
  await bluey.click();
  await expect(bluey).toBeChecked();
});
