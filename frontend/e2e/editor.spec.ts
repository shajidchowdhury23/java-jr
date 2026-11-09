import { expect, test } from '@playwright/test';
import { downloadedSource, goToEndOfLine, openApp, setCode } from './helpers';

test('typing sout and pressing Tab expands the snippet', async ({ page }) => {
  await openApp(page);
  await setCode(
    page,
    `public class Main {
    public static void main(String[] args) {
        
    }
}
`,
  );
  await goToEndOfLine(page, 3);
  await page.keyboard.type('sout');
  await expect(page.locator('.suggest-widget.visible')).toBeVisible();
  await page.keyboard.press('Tab');

  const source = await downloadedSource(page);
  expect(source.text).toContain('System.out.println();');
});

test('a dot after a list variable suggests the list methods', async ({ page }) => {
  await openApp(page);
  await setCode(
    page,
    `import java.util.*;

public class Main {
    public static void main(String[] args) {
        List<String> names = new ArrayList<>();
        
    }
}
`,
  );
  await goToEndOfLine(page, 6);
  await page.keyboard.type('names.');

  const suggestions = page.locator('.suggest-widget');
  // The list is long and only its first rows are on screen, so check one that only List has.
  await expect(suggestions).toContainText('subList');
  await expect(suggestions).toContainText('get(int index)');

  // Typing more narrows the list down to the method we want.
  await page.keyboard.type('str');
  await expect(suggestions).toContainText('stream');
});