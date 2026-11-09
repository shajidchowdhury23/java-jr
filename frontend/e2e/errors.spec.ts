import { expect, test } from '@playwright/test';
import { button, openApp, setCode, terminalCard, terminalLog, waitUntilFinished } from './helpers';

test('a compile error is shown, explained and underlined', async ({ page }) => {
  await openApp(page);
  await setCode(
    page,
    `public class Main {
    public static void main(String[] args) {
        System.out.println("Hello")
    }
}
`,
  );
  await button(page, 'Run').click();
  await waitUntilFinished(page, 'Compilation error');
  await expect(terminalLog(page)).toContainText("';' expected");

  await terminalCard(page).getByRole('tab', { name: /Diagnostics/ }).click();
  await expect(terminalCard(page).getByText('Confirmed error')).toBeVisible();
  await expect(terminalCard(page).getByText(/semicolon/)).toBeVisible();
  await expect(page.locator('.squiggly-error')).not.toHaveCount(0);
});

test('a crash is explained in plain English with the stack trace one click away', async ({ page }) => {
  await openApp(page);
  await setCode(
    page,
    `public class Main {
    public static void main(String[] args) {
        int[] numbers = {1, 2, 3};
        System.out.println("Reading position 5...");
        System.out.println(numbers[5]);
    }
}
`,
  );
  await button(page, 'Run').click();
  await waitUntilFinished(page, 'Runtime error');

  await terminalCard(page).getByRole('tab', { name: /Diagnostics/ }).click();
  await expect(terminalCard(page).getByRole('heading', { name: 'Runtime Error' })).toBeVisible();
  await expect(terminalCard(page).getByText(/valid positions are 0 to 2/)).toBeVisible();

  await terminalCard(page).getByText('Technical details (stack trace)').click();
  await expect(terminalCard(page).getByText(/at Main\.main\(Main\.java:5\)/)).toBeVisible();
});