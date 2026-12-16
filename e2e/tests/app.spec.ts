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
  await expect(page.getByText('Pokémon')).toHaveCount(0); // hidden for Leo in the seed data
});

test("a parent hides a show and it disappears from the child's screen", async ({ page }) => {
  await signIn(page, 'rivera@example.com', 'rivera-demo');
  await pickProfile(page, 'Maria', '1111');

  const leosShows = page.locator('.control').filter({ hasText: 'Shows Leo can see' });
  const bluey = leosShows.getByRole('checkbox', { name: /Bluey/ });

  // Parent: hide Bluey for Leo.
  await bluey.uncheck();
  await expect(bluey).not.toBeChecked(); // the server rebuilt the screen with the new state

  // Child: Bluey is gone.
  await switchProfile(page, 'Leo');
  await expect(page.getByText('Bluey')).toHaveCount(0);

  // Put the data back for the next run.
  await switchProfile(page, 'Maria', '1111');
  await bluey.check();
  await expect(bluey).toBeChecked();
});
