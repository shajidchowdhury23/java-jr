import { expect, type Locator, type Page } from '@playwright/test';
import { readFile } from 'node:fs/promises';

export const editor = (page: Page): Locator => page.locator('.monaco-editor').first();
export const terminalCard = (page: Page): Locator =>
  page.getByRole('region', { name: 'Terminal and diagnostics' });
export const terminalLog = (page: Page): Locator => page.getByRole('log', { name: 'Terminal output' });
export const button = (page: Page, name: string): Locator => page.getByRole('button', { name, exact: true });

/** Opens the app and waits until the editor is ready and the backend answers (no login anywhere). */
export async function openApp(page: Page): Promise<void> {
  await page.goto('/');
  await expect(page.getByRole('link', { name: 'Java Jr home' })).toBeVisible();
  await expect(editor(page)).toBeVisible({ timeout: 30_000 });
  await expect(page.getByText(/JDK 21/)).toBeVisible({ timeout: 30_000 });
}

/**
 * Replaces the editor text by pasting it, exactly as a user would, and waits until the app has taken the
 * new text over. (Pressing the next key straight after the paste can otherwise act on the old text.)
 * The code must have more than one line, because the wait watches the line counter.
 */
export async function setCode(page: Page, code: string): Promise<void> {
  await editor(page).click();
  await page.evaluate((text) => navigator.clipboard.writeText(text), code);
  await page.keyboard.press('ControlOrMeta+A');
  await page.keyboard.press('Delete');
  await expect(page.getByText('Lines: 1', { exact: true })).toBeVisible();
  await page.keyboard.press('ControlOrMeta+V');
  await expect(page.getByText(`Lines: ${code.split('\n').length}`, { exact: true })).toBeVisible();
}

/** The exact text of the editor, read through the Download button (the app's own visible output). */
export async function downloadedSource(page: Page): Promise<{ name: string; text: string }> {
  const [download] = await Promise.all([page.waitForEvent('download'), button(page, 'Download').click()]);
  const text = await readFile(await download.path(), 'utf8');
  return { name: download.suggestedFilename(), text: text.replace(/\r\n/g, '\n') };
}

/** Waits for the footer of the terminal card to show a final status such as "Completed". */
export async function waitUntilFinished(page: Page, label: string): Promise<void> {
  await expect(terminalCard(page).getByText(label, { exact: true })).toBeVisible({ timeout: 60_000 });
}

export async function goToEndOfLine(page: Page, line: number): Promise<void> {
  await page.keyboard.press('ControlOrMeta+Home');
  for (let i = 1; i < line; i++) {
    await page.keyboard.press('ArrowDown');
  }
  await page.keyboard.press('End');
}