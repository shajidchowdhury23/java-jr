import { expect, test } from '@playwright/test';
import { button, downloadedSource, openApp, setCode, terminalCard, terminalLog, waitUntilFinished } from './helpers';

const MESSY = `public class Main{
public static void main(String[]args){
int unused=1;
System.out.println("Hello from Java Jr");
}
}
`;

const TICKER = `public class Main {
    public static void main(String[] args) throws Exception {
        for (int i = 1; i <= 100; i++) {
            System.out.println("Tick " + i);
            Thread.sleep(300);
        }
    }
}
`;

const FINAL = `public class Main {
    public static void main(String[] args) {
        System.out.println("Hello from Java Jr");
    }
}
`;

test('the whole journey from the project brief', async ({ page }) => {
  // Open: no login, the editor is there, the backend answers.
  await openApp(page);
  await expect(page.getByText(/sign in|log in|google/i)).toHaveCount(0);

  // Beautify: untidy code is formatted.
  await setCode(page, MESSY);
  await button(page, 'Beautify').click();
  await expect(page.getByRole('status').filter({ hasText: 'Code formatted' })).toBeVisible();
  const formatted = await downloadedSource(page);
  expect(formatted.name).toBe('Main.java');
  expect(formatted.text).toContain('    public static void main(String[] args) {');
  expect(formatted.text).toContain('        int unused = 1;');

  // Debug: the problem is found and shown with its explanation.
  await button(page, 'Debug').click();
  await expect(terminalCard(page).getByRole('tab', { name: /Diagnostics/ })).toHaveAttribute('aria-selected', 'true', {
    timeout: 60_000,
  });
  await expect(terminalCard(page).getByText('1 warning', { exact: true })).toBeVisible();
  await expect(terminalCard(page).getByText("Unused variable 'unused'")).toBeVisible();

  // Run a long program, then Stop it.
  await setCode(page, TICKER);
  await button(page, 'Run').click();
  await expect(terminalLog(page)).toContainText('Tick 2', { timeout: 60_000 });
  await button(page, 'Stop').click();
  await expect(terminalLog(page)).toContainText('Program stopped by user.');
  await waitUntilFinished(page, 'Stopped');

  // Save the final program, run it, and see it in the history with its status.
  await setCode(page, FINAL);
  await page.keyboard.press('ControlOrMeta+S');
  await expect(page.getByRole('status').filter({ hasText: 'Saved Main.java in this browser' })).toBeVisible();
  await expect(page.getByText('● Saved', { exact: true })).toBeVisible();
  await button(page, 'Run').click();
  await expect(terminalLog(page)).toContainText('Hello from Java Jr', { timeout: 60_000 });
  await waitUntilFinished(page, 'Completed');

  await page.getByRole('button', { name: /Saved Programs/ }).click();
  const drawer = page.getByRole('dialog', { name: 'Saved Programs' });
  await expect(drawer.getByRole('button', { name: 'Open Main.java' })).toBeVisible();
  await expect(drawer.getByText('Completed', { exact: true })).toBeVisible();
  await page.keyboard.press('Escape');

  // Come back later: the history survives a reload, and opening it restores the program.
  await page.reload();
  await expect(page.locator('.monaco-editor').first()).toBeVisible({ timeout: 30_000 });
  await expect(page.getByText('● Saved', { exact: true })).toBeVisible();  
  await button(page, 'New').click();
  await page.getByRole('button', { name: /Saved Programs/ }).click();
  await page.getByRole('dialog', { name: 'Saved Programs' }).getByRole('button', { name: 'Open Main.java' }).click();

  // Download: a valid .java file with exactly the saved program.
  const restored = await downloadedSource(page);
  expect(restored.name).toBe('Main.java');
  expect(restored.text).toBe(FINAL);
});